package com.trackr.core.network.remote.amap

/**
 * 高德地铁图（map.amap.com/service/subway）城市映射表。
 *
 * 高德的地铁数据 URL 形如 `srhdata=4403_drw_shenzhen.json`：4 位城市码 + 城市拼音，二者都必须精确匹配。
 * 城市码不是国标 6 位 adcode 的前 4 位（直辖市是省码+00，如北京 1100 / 上海 3100），
 * 拼音也不能从城市名可靠推导，所以这里内置一张全国有地铁城市的对照表（已逐一实测接口可用）。
 */
object AmapMetroCityCatalog {

    /** 高德地铁图城市引用：4 位城市码 + 拼音（全小写）。 */
    data class Ref(val code: String, val pinyin: String)

    private val BY_NAME: Map<String, Ref> = mapOf(
        "北京" to Ref("1100", "beijing"),
        "上海" to Ref("3100", "shanghai"),
        "天津" to Ref("1200", "tianjin"),
        "重庆" to Ref("5000", "chongqing"),
        "广州" to Ref("4401", "guangzhou"),
        "深圳" to Ref("4403", "shenzhen"),
        "东莞" to Ref("4419", "dongguan"),
        "佛山" to Ref("4406", "foshan"),
        "南京" to Ref("3201", "nanjing"),
        "苏州" to Ref("3205", "suzhou"),
        "无锡" to Ref("3202", "wuxi"),
        "常州" to Ref("3204", "changzhou"),
        "杭州" to Ref("3301", "hangzhou"),
        "宁波" to Ref("3302", "ningbo"),
        "温州" to Ref("3303", "wenzhou"),
        "绍兴" to Ref("3306", "shaoxing"),
        "成都" to Ref("5101", "chengdu"),
        "武汉" to Ref("4201", "wuhan"),
        "西安" to Ref("6101", "xian"),
        "沈阳" to Ref("2101", "shenyang"),
        "大连" to Ref("2102", "dalian"),
        "青岛" to Ref("3702", "qingdao"),
        "济南" to Ref("3701", "jinan"),
        "郑州" to Ref("4101", "zhengzhou"),
        "长沙" to Ref("4301", "changsha"),
        "合肥" to Ref("3401", "hefei"),
        "福州" to Ref("3501", "fuzhou"),
        "厦门" to Ref("3502", "xiamen"),
        "南昌" to Ref("3601", "nanchang"),
        "昆明" to Ref("5301", "kunming"),
        "贵阳" to Ref("5201", "guiyang"),
        "南宁" to Ref("4501", "nanning"),
        "石家庄" to Ref("1301", "shijiazhuang"),
        "太原" to Ref("1401", "taiyuan"),
        "兰州" to Ref("6201", "lanzhou"),
        "乌鲁木齐" to Ref("6501", "wulumuqi"),
        "哈尔滨" to Ref("2301", "haerbin"),
        "长春" to Ref("2201", "changchun"),
        "呼和浩特" to Ref("1501", "huhehaote"),
        "徐州" to Ref("3203", "xuzhou"),
        "南通" to Ref("3206", "nantong"),
        "洛阳" to Ref("4103", "luoyang"),
        "台州" to Ref("3310", "taizhou"),
        "金华" to Ref("3307", "jinhua")
    )

    /**
     * 按城市名查地铁图引用。城市名可能带「市」后缀（如「深圳市」），先去掉再查。
     */
    fun refOf(cityName: String): Ref? {
        val clean = cityName.trim()
            .removeSuffix("市")
            .removeSuffix("地区")
            .removeSuffix("自治州")
        return BY_NAME[clean]
    }

    /** 是否有该城市的地铁静态数据 */
    fun hasMetro(cityName: String): Boolean = refOf(cityName) != null

    /** 全部支持地铁的城市名（用于城市选择器标记） */
    val supportedCities: Set<String> get() = BY_NAME.keys
}
