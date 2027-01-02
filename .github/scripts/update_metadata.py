#!/usr/bin/env python3
import os
import re
import json
import datetime
import hashlib
import subprocess
import urllib.error
import urllib.request

ABIS = ("arm64-v8a", "armeabi-v7a")


def load_assets_from_dir(asset_dir, version_name):
    """本地测试 / 离线生成用：从目录读取 APK 大小和 SHA-256。"""
    assets = []
    for abi in ABIS:
        path = os.path.join(asset_dir, f"trackrplus-{version_name}-{abi}.apk")
        if not os.path.isfile(path):
            continue
        digest = hashlib.sha256()
        with open(path, "rb") as f:
            for chunk in iter(lambda: f.read(1024 * 1024), b""):
                digest.update(chunk)
        assets.append({
            "name": os.path.basename(path),
            "size": os.path.getsize(path),
            "digest": f"sha256:{digest.hexdigest()}",
        })
    return assets


def load_assets_from_event(event_path, tag):
    if not event_path or not os.path.isfile(event_path):
        return []
    try:
        with open(event_path, "r", encoding="utf-8") as f:
            event = json.load(f)
    except Exception:
        return []
    release = event.get("release") or {}
    release_tag = release.get("tag_name") or event.get("ref", "").replace("refs/tags/", "")
    if tag and release_tag and release_tag != tag:
        return []
    return list(release.get("assets") or [])


def load_assets_from_api(repo, tag, token):
    if not token or not tag:
        return []
    url = f"https://api.github.com/repos/{repo}/releases/tags/{tag}"
    request = urllib.request.Request(url, headers={
        "Authorization": f"Bearer {token}",
        "Accept": "application/vnd.github+json",
        "User-Agent": "TrackrPlus-Release-Workflow",
    })
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            release = json.loads(response.read().decode("utf-8"))
        return list(release.get("assets") or [])
    except Exception as e:
        print(f"Warning: Failed to load release assets from GitHub API: {e}")
        return []


def downloaded_sha256(asset, token=None):
    url = asset.get("browser_download_url")
    if not url:
        return "", 0
    request = urllib.request.Request(url, headers={"User-Agent": "TrackrPlus-Release-Workflow"})
    if token:
        request.add_header("Authorization", f"Bearer {token}")
    digest = hashlib.sha256()
    size = 0
    try:
        with urllib.request.urlopen(request, timeout=180) as response:
            for chunk in iter(lambda: response.read(1024 * 1024), b""):
                if not chunk:
                    break
                digest.update(chunk)
                size += len(chunk)
        return digest.hexdigest(), size
    except Exception as e:
        print(f"Warning: Failed to download release asset {url}: {e}")
        return "", 0


def asset_digest(asset, token=None):
    raw = (asset.get("digest") or "").strip().lower()
    if raw.startswith("sha256:"):
        raw = raw[len("sha256:"):]
    if len(raw) == 64 and all(c in "0123456789abcdef" for c in raw):
        return raw
    return ""


def main():
    tag = os.environ.get("TAG_NAME", "").strip()
    # 如果 tag 来自 ref，例如 refs/tags/v0.0.3，提取 tag 名
    if tag.startswith("refs/tags/"):
        tag = tag.replace("refs/tags/", "")

    repo = os.environ.get("GITHUB_REPOSITORY", "TiG-Kira/TrackrPlus")
    release_body = os.environ.get("RELEASE_BODY", "").strip()
    token = os.environ.get("GITHUB_TOKEN", "").strip()

    # 版本名称：如果 tag 为形如 v0.0.3，则去掉前导 v
    version_name = tag.lstrip("v") if tag else "0.0.1"

    # 从 androidApp/build.gradle.kts 中解析 versionCode 与 versionName（若 tag 未指定）
    version_code = 1
    gradle_path = "androidApp/build.gradle.kts"
    if os.path.exists(gradle_path):
        with open(gradle_path, "r", encoding="utf-8") as f:
            content = f.read()
            match_code = re.search(r"versionCode\s*=\s*(\d+)", content)
            if match_code:
                version_code = int(match_code.group(1))
            if not tag:
                match_name = re.search(r'versionName\s*=\s*"([^"]+)"', content)
                if match_name:
                    version_name = match_name.group(1)

    # 提取 changelog
    changelog = release_body
    if not changelog:
        try:
            # 尝试获取最近一次提交信息作为 changelog 兜底
            commit_msg = subprocess.check_output(
                ["git", "log", "-1", "--pretty=format:%s\n%b"],
                text=True
            ).strip()
            changelog = commit_msg if commit_msg else f"发布版本 {tag or version_name}"
        except Exception:
            changelog = f"发布版本 {tag or version_name}"

    # 版本比较只看 versionCode：每个测试版、以及之后的正式版，versionCode 都要比上一个发出去的大。
    # 带后缀的 tag（v0.1.13-beta.1、v0.2.0-rc.1）是测试版：只写 update-beta.json，
    # 打开「接收测试版」的 App 才会去读；没打开的和旧版本 App 只读 update.json，看不到测试版。
    is_beta = "-" in version_name
    out_dir = os.environ.get("OUTPUT_DIR", "update-branch")
    out_files = ["update-beta.json"] if is_beta else ["update.json", "version.json"]
    out_json_path = os.path.join(out_dir, out_files[0])

    min_supported_version_code = 1
    force_update = False
    old_data = {}

    # 读取旧 update.json 以继承旧有配置
    if os.path.exists(out_json_path):
        try:
            with open(out_json_path, "r", encoding="utf-8") as f:
                old_data = json.load(f)
                min_supported_version_code = old_data.get("minSupportedVersionCode", 1)
                force_update = old_data.get("forceUpdate", False)
        except Exception as e:
            print(f"Warning: Failed to read existing {out_json_path}: {e}")

    # 同一版本重跑（如手动补写资产校验信息）时，若没有新的发布说明，保留原有 changelog，
    # 避免被最近一次提交（可能是文档修改）覆盖。
    if not release_body and old_data.get("versionCode") == version_code and old_data.get("versionName") == version_name:
        old_changelog = (old_data.get("changelog") or "").strip()
        if old_changelog:
            changelog = old_changelog

    publish_time = datetime.date.today().isoformat()
    download_url = (
        f"https://github.com/{repo}/releases/tag/{tag}"
        if tag
        else f"https://github.com/{repo}/releases"
    )

    # 按 ABI 分包：release 资产统一命名 trackrplus-<版本>-<abi>.apk，App 按设备架构直接下对应包。
    # 没有 tag（workflow_dispatch 手动触发）时不写细分地址，App 回退到 downloadUrl。
    download_urls = {}
    download_sizes = {}
    download_sha256 = {}
    if tag:
        asset_base = f"https://github.com/{repo}/releases/download/{tag}"
        download_urls = {
            abi: f"{asset_base}/trackrplus-{version_name}-{abi}.apk"
            for abi in ABIS
        }

        # 大小 / SHA-256 从 release 资产元数据取：优先本地目录（离线生成），其次 release 事件负载，
        # 最后带 token 查 GitHub API。release 刚创建时 tag push 那次还没资产，此时保留同版本旧值。
        asset_dir = os.environ.get("RELEASE_ASSETS_DIR", "").strip()
        assets = load_assets_from_dir(asset_dir, version_name) if asset_dir else []
        if not assets:
            assets = load_assets_from_event(os.environ.get("GITHUB_EVENT_PATH", ""), tag)
        if not assets:
            assets = load_assets_from_api(repo, tag, token)
        assets_by_name = {a.get("name"): a for a in assets if a.get("name")}

        for abi in ABIS:
            asset_name = f"trackrplus-{version_name}-{abi}.apk"
            asset = assets_by_name.get(asset_name)
            if not asset:
                continue
            size = int(asset.get("size") or 0)
            sha = asset_digest(asset, token)
            if (size <= 0 or not sha) and asset.get("browser_download_url"):
                got_sha, got_size = downloaded_sha256(asset, token)
                sha = sha or got_sha
                size = size or got_size
            if size > 0 and len(sha) == 64:
                download_sizes[abi] = size
                download_sha256[abi] = sha

        # tag push 与 release published 两个 workflow 并发；若本次还没拿到资产元数据，
        # 同一版本的旧 update.json 里已有的大小 / 哈希不要被清掉。
        if old_data.get("versionCode") == version_code and old_data.get("versionName") == version_name:
            old_sizes = old_data.get("downloadSizes") or {}
            old_sha = old_data.get("downloadSha256") or {}
            for abi in ABIS:
                if abi not in download_sizes and isinstance(old_sizes.get(abi), int) and old_sizes.get(abi) > 0:
                    download_sizes[abi] = old_sizes[abi]
                    if isinstance(old_sha.get(abi), str) and old_sha.get(abi):
                        download_sha256[abi] = old_sha[abi].lower()

    update_data = {
        "versionCode": version_code,
        "versionName": version_name,
        "minSupportedVersionCode": min_supported_version_code,
        "changelog": changelog,
        "downloadUrl": download_url,
        "downloadUrls": download_urls,
        "sizeBytes": 0,
        "sha256": "",
        "downloadSizes": download_sizes,
        "downloadSha256": download_sha256,
        "publishTime": publish_time,
        "forceUpdate": force_update
    }

    os.makedirs(out_dir, exist_ok=True)
    for filename in out_files:
        target = os.path.join(out_dir, filename)
        with open(target, "w", encoding="utf-8") as f:
            json.dump(update_data, f, ensure_ascii=False, indent=2)
            f.write("\n")

    print(f"Successfully updated {', '.join(out_files)} in {out_dir}:")
    print(json.dumps(update_data, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
