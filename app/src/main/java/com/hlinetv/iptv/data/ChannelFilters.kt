package com.hlinetv.iptv.data

import androidx.compose.runtime.Immutable
import com.hlinetv.iptv.R
import java.util.Locale

@Immutable
data class ChannelFilterOption(
    val id: String,
    val labelRes: Int? = null,
    val rawLabel: String? = null,
    val count: Int,
)

object ChannelFilters {

    const val ID_ALL = "__filter_all__"
    private const val ID_HD = "__filter_hd__"
    private const val ID_YT = "__filter_yt__"
    private const val ID_DIRECT = "__filter_direct__"

    // Chinese categories
    private const val ID_CN_CCTV = "__cn_cctv__"
    private const val ID_CN_SAT = "__cn_sat__"
    private const val ID_CN_NEWS = "__cn_news__"
    private const val ID_CN_GEN = "__cn_gen__"
    private const val ID_CN_MOVIES = "__cn_movies__"
    private const val ID_CN_SPORTS = "__cn_sports__"
    private const val ID_CN_ANIME = "__cn_anime__"
    private const val ID_CN_MUSIC = "__cn_music__"
    private const val ID_CN_DOC = "__cn_doc__"

    // US / International categories
    private const val ID_US_NETWORKS = "__us_networks__"
    private const val ID_US_NEWS = "__us_news__"
    private const val ID_US_SPORTS = "__us_sports__"
    private const val ID_US_MOVIES = "__us_movies__"
    private const val ID_US_DOCS = "__us_docs__"
    private const val ID_US_ENT = "__us_ent__"
    private const val ID_US_KIDS = "__us_kids__"
    private const val ID_US_MUSIC = "__us_music__"
    private const val ID_US_SPANISH = "__us_spanish__"
    private const val ID_US_LOCAL = "__us_local__"

    // Country / China province sub-grouping prefixes
    private const val ID_COUNTRY_PREFIX = "__cc_"
    private const val ID_COUNTRY_OTHER = "__cc_OTHER__"
    private const val ID_PROV_PREFIX = "__prov_"
    private const val ID_PROV_OTHER = "__prov_OTHER__"
    private const val ID_RANGE_PREFIX = "__range_"

    private data class ProvinceRule(val id: String, val label: String, val keywords: List<String>)

    private val CHINA_PROVINCE_RULES = listOf(
        ProvinceRule("CCTV", "央视", listOf("cctv", "央视", "央視", "cgtn", "cetv", "chc", "春晚")),
        ProvinceRule("SAT", "卫视", listOf("卫视", "衛視")),
        ProvinceRule(
            "JJJ",
            "京津冀",
            listOf(
                "北京", "brtv", "btv", "卡酷", "纪实科教",
                "天津", "津南",
                "河北", "石家庄", "唐山", "保定", "邢台", "邯郸", "任丘", "兴隆", "平泉", "昌黎", "清河", "滦平",
            ),
        ),
        ProvinceRule(
            "JZH",
            "江浙沪",
            listOf(
                "上海", "东方", "五星体育", "纪实人文", "第一财经", "新视觉", "新纪实",
                "江苏", "南京", "苏州", "无锡", "常州", "扬州", "徐州", "南通", "镇江", "句容", "常熟", "新沂", "武进", "优漫",
                "浙江", "杭州", "宁波", "温州", "绍兴", "嘉兴", "湖州", "金华", "衢州", "衢江", "台州", "丽水", "舟山",
                "钱江", "之江", "中国蓝", "东阳", "上虞", "余姚", "余杭", "兰溪", "云和", "嵊州", "嵊泗", "平湖", "庆元",
                "开化", "文成", "新昌", "松阳", "武义", "永嘉", "洞头", "海宁", "缙云", "苍南", "萧山", "诸暨", "象山",
                "遂昌", "青田", "龙泉", "龙游", "普陀",
            ),
        ),
        ProvinceRule(
            "DB",
            "东北",
            listOf(
                "辽宁", "沈阳", "大连", "朝阳",
                "吉林", "长春", "延边", "九台", "德惠", "敦化", "汪清", "舒兰", "辉南", "长白", "东丰", "双辽",
                "柳河", "桦甸", "珲春", "白山", "磐石", "通化", "靖宇", "龙井", "长影",
                "黑龙江", "哈尔滨", "七台河", "龙视",
            ),
        ),
        ProvinceRule(
            "HN",
            "华南",
            listOf(
                "广东", "广州", "深圳", "珠江", "南方", "大湾区", "东莞", "佛山", "珠海", "中山", "惠州", "汕头", "湛江", "茂名", "江门", "潮州", "嘉佳",
                "广西", "南宁", "桂林", "来宾", "南国都市",
                "福建", "福州", "fztv", "厦门", "泉州", "漳州", "云霄", "东南", "海峡",
                "海南", "海口", "三沙",
            ),
        ),
        ProvinceRule(
            "XN",
            "西南",
            listOf(
                "四川", "成都", "乐至", "剑阁", "名山", "夹江", "广元", "广安", "旺苍", "松潘", "汶川", "沐川", "荥经", "营山", "雅安", "青川", "朝天", "康巴", "峨眉",
                "重庆", "璧山", "江津",
                "云南", "昆明",
                "贵州", "贵阳",
                "西藏", "拉萨",
            ),
        ),
        ProvinceRule(
            "XB",
            "西北",
            listOf(
                "陕西", "西安", "农林",
                "甘肃", "兰州", "嘉峪关", "天祝", "张掖", "永昌", "白银", "西峰", "金川",
                "宁夏", "银川",
                "青海", "西宁",
                "新疆", "兵团", "石河子", "奎屯", "乌鲁木齐",
            ),
        ),
        ProvinceRule(
            "HZ",
            "华中",
            listOf(
                "河南", "郑州", "新野", "永城", "荥阳", "梨园", "大象",
                "湖北", "武汉", "江夏", "荆门", "宜昌",
                "湖南", "长沙", "芒果", "金鹰",
                "江西", "南昌",
            ),
        ),
        ProvinceRule(
            "HD",
            "华东",
            listOf(
                "山东", "济南", "青岛", "齐鲁",
                "安徽", "合肥", "亳州", "固镇", "广德", "祁门",
            ),
        ),
        ProvinceRule(
            "HB_NORTH",
            "华北",
            listOf(
                "山西", "太原", "万荣", "古县", "太谷", "怀仁", "长子", "黄河",
                "内蒙古", "内蒙", "呼和浩特",
            ),
        ),
    )

    private val PROVINCE_BY_ID = CHINA_PROVINCE_RULES.associateBy { it.id }

    private fun detectChinaProvince(ch: Channel): String? {
        val text = "${ch.name} ${ch.tvgName.orEmpty()}".lowercase()
        for (rule in CHINA_PROVINCE_RULES) {
            if (rule.keywords.any { text.contains(it) }) return rule.id
        }
        return null
    }

    private const val MIN_LIST_FOR_FILTERS = 16
    private const val RANGE_BUCKET_SIZE = 50

    // ---- Group classification patterns ----
    private val US_GROUP_KEYWORDS = listOf("美国", "美國", "usa", "u.s.", "united states", "america")
    private val MULTI_COUNTRY_GROUP_KEYWORDS = listOf(
        "其他", "国际", "國際", "海外", "全球", "世界", "欧美", "歐美", "欧洲", "歐洲",
        "亚洲", "亞洲", "东南亚", "東南亞", "中东", "中東", "拉美", "美洲", "非洲",
        "other", "international", "world", "global", "europe", "asia", "foreign", "misc", "unsorted",
    )
    private val CHINESE_GROUP_KEYWORDS = listOf(
        "中国", "中國", "大陆", "大陸", "内地", "內地", "央视", "央視", "卫视", "衛視",
        "香港", "澳门", "澳門", "台湾", "台灣", "港澳", "港台", "华语", "華語", "中文",
        "china", "hong kong", "taiwan", "macau", "cctv", "mandarin", "cantonese",
    )

    // ---- US FCC 4-letter local station callsign regex (e.g. WABC, KCBS, KTLA, WPIX) ----
    private val US_CALLSIGN_REGEX = Regex("(?<![A-Za-z])[WK][A-Z]{3}(?:-(?:TV|DT|CD|LD))?(?![A-Za-z])")

    // ---- Quality ----
    private val HD_KEYWORDS = listOf("4k", "uhd", "2160", "1080", "fhd", "高清", "超清", "蓝光", "藍光", " hd", "hd ")

    // ---- Chinese category keywords ----
    private val CN_CCTV_KW = listOf("cctv", "央视", "央視", "cgtn")
    private val CN_SAT_KW = listOf("卫视", "衛視")
    private val CN_NEWS_KW = listOf(
        "新闻", "新聞", "资讯", "資訊", "财经", "財經", "tvbs", "东森", "東森", "中天",
        "三立", "凤凰", "鳳凰", "无线新闻", "無線新聞", "有线新闻", "有線新聞",
        "寰宇", "非凡", "年代", "壹电视", "壹電視", "镜电视", "鏡電視", "news",
    )
    private val CN_GEN_KW = listOf(
        "综合", "綜合", "翡翠", "明珠", "j2", "viutv", "hoy", "台视", "台視",
        "中视", "中視", "华视", "華視", "公视", "公視", "民视", "民視", "八大", "大爱", "大愛",
    )
    private val CN_MOVIES_KW = listOf(
        "电影", "電影", "影视", "影視", "剧场", "劇場", "戏剧", "戲劇", "戏曲", "戲曲",
        "纬来电影", "緯來電影", "龙祥", "龍祥", "星卫", "星衛", "洋片", "好莱坞", "好萊塢", "hbo", "movie", "cinema",
    )
    private val CN_SPORTS_KW = listOf(
        "体育", "體育", "纬来体育", "緯來體育", "博斯", "爱尔达体育", "愛爾達體育", "高尔夫", "高爾夫", "足球", "sport", "nba",
    )
    private val CN_ANIME_KW = listOf(
        "动漫", "動漫", "卡通", "少儿", "少兒", "动画", "動畫", "幼幼", "momo", "木棉花", "ani-one", "anime", "kids",
    )
    private val CN_MUSIC_KW = listOf("综艺", "綜藝", "娱乐", "娛樂", "音乐", "音樂", "mtv", "music")
    private val CN_DOC_KW = listOf("纪实", "紀實", "纪录", "紀錄", "科教", "探索", "地理", "discovery", "natgeo", "history")

    // ---- US / International category keywords ----
    private val US_NETWORKS_KW = listOf(
        "abc ", " abc", "cbs ", " cbs", "nbc ", " nbc", "fox ", " fox", "pbs", "the cw", " cw",
        "ion ", "ion tv", "ion television", "mynetwork", "metv", "cozi", "bounce", "grit", "laff",
        "univision", "telemundo", "bbc one", "bbc two", "itv", "channel 4", "channel 5", "cbc", "ctv", "global tv",
    )
    private val US_NEWS_KW = listOf(
        "news", "cnn", "msnbc", "cnbc", "bloomberg", "c-span", "cspan", "newsmax", "newsnation",
        "weather", "accuweather", "livenow", "court tv", "cheddar", "yahoo finance", "hln",
        "fox business", "scripps", "oann", "tyt", "sky news", "euronews", "france 24", "al jazeera",
        "nhk world", "dw ", "bbc news", "cp24", "bnn", "finance", "business", "politics", "info",
    )
    private val US_SPORTS_KW = listOf(
        "sport", "espn", "fs1", "fs2", "nfl", "nba", "mlb", "nhl", "mls", "ufc", "wwe", "pga",
        "golf", "tennis", "nascar", "racing", "motortrend", "f1", "soccer", "football", "baseball",
        "hockey", "boxing", "mma", "tudn", "bein", "bally", "fanduel", "yes network", "nesn", "msg",
        "masn", "sny", "marquee", "altitude", "big ten", "sec network", "acc network", "pac-12",
        "outdoor", "pursuit", "mavtv", "willow", "dazn", "eurosport", "tsn", "sportsnet", "stadium",
    )
    private val US_MOVIES_KW = listOf(
        "movie", "cinema", "film", "hbo", "cinemax", "showtime", "starz", "amc", "tnt", "tbs",
        "fx ", "fxx", "fxm", "syfy", "paramount", "tcm", "hallmark", "lifetime", "mgm", "ifc",
        "sundance", "lmn", "mystery", "drama", "action", "thriller", "horror", "sci-fi", "scifi",
        "western", "crime", "classic", "reelz", "flix", "epix", "encore", "pixl", "cine", "series",
    )
    private val US_DOCS_KW = listOf(
        "discovery", "national geographic", "nat geo", "natgeo", "history", "a&e", "animal planet",
        "science", "smithsonian", "tlc", "investigation", "travel", "hgtv", "food network", "cooking",
        "diy", "magnolia", "nasa", "curiosity", "military", "wild", "nature", "earth", "doc",
        "biography", "fyi", "ovation", "destination", "taste", "home",
    )
    private val US_ENT_KW = listOf(
        "bravo", "e! ", "comedy", "vh1", "bet", "own ", "we tv", "oxygen", "trutv", "gsn",
        "game show", "tv land", "logo", "pop tv", "vice", "fuse", "axs", "qvc", "hsn", "style",
        "fashion", "lifestyle", "reality", "talk", "entertainment", "usa network", "freeform", "wgn",
        "pluto", "tubi", "xumo", "roku", "buzzr", "nosy", "failarmy", "pet collective",
    )
    private val US_KIDS_KW = listOf(
        "disney", "nickelodeon", "nick ", "nickjr", "nick jr", "cartoon", "boomerang", "pbs kids",
        "babyfirst", "kids", "toon", "anime", "crunchyroll", "retrocrush", "hidive", "adult swim",
        "teennick", "family", "junior", "cbbc", "cbeebies", "treehouse", "lego", "pokemon",
    )
    private val US_MUSIC_KW = listOf(
        "music", "mtv", "vevo", "stingray", "trace", "cmt", "qello", "jazz", "rock", "hip hop",
        "hip-hop", "country", "concert", "mezzo", "radio", "hits", "pop music", "classical", "k-pop", "kpop",
    )
    private val US_SPANISH_KW = listOf(
        "univision", "telemundo", "unimas", "unimás", "galavision", "galavisión", "estrella",
        "azteca", "español", "espanol", "spanish", "latino", "deportes", "vix", "caracol", "rcn",
        "televisa", "telefe", "noticias", "cine latino", "pasiones", "bandamax",
    )
    private val US_LOCAL_CITIES = listOf(
        "new york", "los angeles", "chicago", "miami", "dallas", "houston", "boston", "seattle",
        "san francisco", "bay area", "atlanta", "detroit", "denver", "phoenix", "philadelphia",
        "washington", "tampa", "orlando", "minneapolis", "cleveland", "sacramento", "st. louis",
        "pittsburgh", "baltimore", "charlotte", "portland", "san diego", "las vegas", "austin",
        "texas", "california", "florida", "ohio", "michigan", "virginia", "carolina", "new jersey",
    )

    // ---- Country metadata & multi-signal detection for "其他国家" / "International" ----
    private data class CountryDef(
        val code: String,
        val flag: String,
        val zhName: String,
        val enName: String,
        val nameKeywords: List<String>,
        val urlTlds: List<String>,
    )

    private val COUNTRIES = listOf(
        CountryDef("UK", "🇬🇧", "英国", "UK", listOf("bbc", "itv", "sky news", "sky sports", "channel 4", "channel 5", "gb news", "uk:", "[uk]", "(uk)", "britain", "british", "england", "scotland", "wales", "london"), listOf(".co.uk/", ".uk/")),
        CountryDef("US", "🇺🇸", "美国", "USA", listOf("usa", "us:", "[us]", "(us)", "cnn", "fox news", "msnbc", "cnbc", "nbc", "cbs", "abc news", "espn", "pbs", "hbo", "newsmax", "c-span"), listOf(".us/")),
        CountryDef("CA", "🇨🇦", "加拿大", "Canada", listOf("canada", "canadian", "ca:", "[ca]", "(ca)", "cbc", "ctv", "cp24", "tva ", "ici ", "global news", "citytv", "sportsnet", "tsn", "quebec", "toronto", "montreal"), listOf(".ca/")),
        CountryDef("DE", "🇩🇪", "德国", "Germany", listOf("germany", "german", "de:", "[de]", "(de)", "ard ", "zdf", "rtl ", "prosieben", "sat.1", "sat 1", "vox", "kabel eins", "n-tv", "welt", "wdr", "ndr", "mdr", "swr", "br ", "hr ", "rbb", "dw ", "deutsche", "arte de", "3sat", "phoenix", "tagesschau", "kika", "sport1"), listOf(".de/")),
        CountryDef("FR", "🇫🇷", "法国", "France", listOf("france", "french", "fr:", "[fr]", "(fr)", "tf1", "bfm", "cnews", "lci", "m6 ", "w9 ", "tmc", "arte fr", "canal+", "canal plus", "gulli", "tv5", "rmc", "c8 ", "nrj", "cherie", "equipe", "paris"), listOf(".fr/")),
        CountryDef("IT", "🇮🇹", "意大利", "Italy", listOf("italy", "italian", "it:", "[it]", "(it)", "rai ", "rai1", "rai2", "rai3", "mediaset", "canale 5", "italia 1", "rete 4", "la7", "sky tg24", "tgcom", "tv8", "nove", "dmax it", "cielo"), listOf(".it/")),
        CountryDef("ES", "🇪🇸", "西班牙", "Spain", listOf("spain", "spanish", "es:", "[es]", "(es)", "rtve", "tve", "la 1", "la 2", "antena 3", "telecinco", "cuatro", "lasexta", "24h ", "clan", "teledeporte", "tv3", "telemadrid", "canal sur", "etb", "mega", "neox", "nova"), listOf(".es/")),
        CountryDef("AU", "🇦🇺", "澳大利亚", "Australia", listOf("australia", "aussie", "au:", "[au]", "(au)", "abc au", "abc news au", "sbs ", "7news", "seven", "9news", "nine ", "10 news", "ten ", "sky news au", "foxtel"), listOf(".com.au/", ".au/")),
        CountryDef("JP", "🇯🇵", "日本", "Japan", listOf("japan", "jp:", "[jp]", "(jp)", "nhk", "tbs", "fuji", "ntv", "tv asahi", "tv tokyo", "bs ", "bs1", "bs4", "bs5", "bs6", "bs7", "bs8", "bs11", "bs12", "wowow", "tokyo mx", "kansai", "mbs", "ytv", "abema", "nippon", "日本", "朝日", "富士", "东京", "東京"), listOf(".co.jp/", ".jp/")),
        CountryDef("KR", "🇰🇷", "韩国", "Korea", listOf("korea", "kr:", "[kr]", "(kr)", "kbs", "mbc", "sbs", "jtbc", "tvn", "ytn", "ebs", "arirang", "mbn", "channel a", "tv chosun", "mnet", "ocn", "yonhap", "韩国", "韓國"), listOf(".co.kr/", ".kr/")),
        CountryDef("TW", "🇹🇼", "中国台湾", "Taiwan", listOf("taiwan", "tw:", "[tw]", "(tw)", "tvbs", "东森", "東森", "中天", "三立", "民视", "民視", "台视", "台視", "中视", "中視", "华视", "華視", "公视", "公視", "年代", "非凡", "寰宇", "纬来", "緯來", "八大", "大爱", "大愛", "壹电视", "壹電視", "镜电视", "鏡電視", "台湾", "台灣"), listOf(".com.tw/", ".tw/")),
        CountryDef("HK", "🇭🇰", "中国香港", "Hong Kong", listOf("hong kong", "hk:", "[hk]", "(hk)", "tvb", "翡翠", "明珠", "无线", "無線", "viutv", "hoy", "now ", "有线", "有線", "凤凰", "鳳凰", "rthk", "港台", "香港"), listOf(".com.hk/", ".hk/")),
        CountryDef("CN", "🇨🇳", "中国大陆", "China", listOf("china", "cn:", "[cn]", "(cn)", "cctv", "cgtn", "央视", "央視", "卫视", "衛視", "北京", "上海", "广东", "廣東", "湖南", "浙江", "江苏", "江蘇", "深圳", "中国", "中國"), listOf(".cn/")),
        CountryDef("SG", "🇸🇬", "新加坡", "Singapore", listOf("singapore", "sg:", "[sg]", "(sg)", "cna", "channel newsasia", "mediacorp", "channel 5 sg", "channel 8", "channel u", "suria", "vasantham", "新加坡"), listOf(".com.sg/", ".sg/")),
        CountryDef("MY", "🇲🇾", "马来西亚", "Malaysia", listOf("malaysia", "my:", "[my]", "(my)", "astro", "rtm", "tv1 my", "tv2 my", "tv3 my", "bernama", "8tv", "ntv7", "马来西亚", "馬來西亞"), listOf(".com.my/", ".my/")),
        CountryDef("NL", "🇳🇱", "荷兰", "Netherlands", listOf("netherlands", "dutch", "nl:", "[nl]", "(nl)", "npo ", "npo1", "npo2", "npo3", "rtl 4", "rtl 5", "rtl 7", "rtl 8", "sbs6", "veronica", "nos ", "at5", "bvn"), listOf(".nl/")),
        CountryDef("BE", "🇧🇪", "比利时", "Belgium", listOf("belgium", "belgian", "be:", "[be]", "(be)", "vrt", "een", "canvas", "vtm", "rtbf", "la une", "tipik", "rtl tvi", "ketnet"), listOf(".be/")),
        CountryDef("CH", "🇨🇭", "瑞士", "Switzerland", listOf("switzerland", "swiss", "ch:", "[ch]", "(ch)", "srf ", "rts ", "rsi ", "3+ ", "telezuri", "leman bleu"), listOf(".ch/")),
        CountryDef("AT", "🇦🇹", "奥地利", "Austria", listOf("austria", "austrian", "at:", "[at]", "(at)", "orf ", "orf1", "orf2", "orf3", "servustv", "puls 4", "oe24"), listOf(".at/")),
        CountryDef("SE", "🇸🇪", "瑞典", "Sweden", listOf("sweden", "swedish", "se:", "[se]", "(se)", "svt", "tv4 se", "kanal 5", "kunskapskanalen", "aftonbladet"), listOf(".se/")),
        CountryDef("NO", "🇳🇴", "挪威", "Norway", listOf("norway", "norwegian", "no:", "[no]", "(no)", "nrk", "tv 2 no", "tv2 norway", "tvnorge"), listOf(".no/")),
        CountryDef("DK", "🇩🇰", "丹麦", "Denmark", listOf("denmark", "danish", "dk:", "[dk]", "(dk)", "dr1", "dr2", "dr ", "tv 2 dk", "tv2 denmark", "folketinget"), listOf(".dk/")),
        CountryDef("FI", "🇫🇮", "芬兰", "Finland", listOf("finland", "finnish", "fi:", "[fi]", "(fi)", "yle", "mtv3", "nelonen", "jim fi"), listOf(".fi/")),
        CountryDef("PL", "🇵🇱", "波兰", "Poland", listOf("poland", "polish", "pl:", "[pl]", "(pl)", "tvp", "polsat", "tvn24", "tvn ", "republika", "trwam", "eska"), listOf(".pl/")),
        CountryDef("PT", "🇵🇹", "葡萄牙", "Portugal", listOf("portugal", "portuguese", "pt:", "[pt]", "(pt)", "rtp", "sic ", "tvi ", "cmtv", "porto canal"), listOf(".pt/")),
        CountryDef("RU", "🇷🇺", "俄罗斯", "Russia", listOf("russia", "russian", "ru:", "[ru]", "(ru)", "rt ", "russia today", "первый", "россия", "нтв", "тнт", "стс", "рен тв", "матч", "звезда", "rtr", "ntv ru"), listOf(".ru/")),
        CountryDef("UA", "🇺🇦", "乌克兰", "Ukraine", listOf("ukraine", "ukrainian", "ua:", "[ua]", "(ua)", "1+1", "ictv", "inter ua", "suspilne", "espreso", "pryamiy", "24 канал"), listOf(".ua/")),
        CountryDef("GR", "🇬🇷", "希腊", "Greece", listOf("greece", "greek", "gr:", "[gr]", "(gr)", "ert ", "ert1", "ert2", "ert3", "mega gr", "ant1", "alpha gr", "skai", "star gr", "open beyond"), listOf(".gr/")),
        CountryDef("TR", "🇹🇷", "土耳其", "Turkey", listOf("turkey", "turkish", "tr:", "[tr]", "(tr)", "trt", "atv tr", "show tv", "kanal d", "star tv", "haberturk", "ntv tr", "cnn turk", "halk tv", "now tr", "a haber"), listOf(".com.tr/", ".tr/")),
        CountryDef("IN", "🇮🇳", "印度", "India", listOf("india", "indian", "in:", "[in]", "(in)", "dd ", "doordarshan", "ndtv", "aaj tak", "india tv", "zee ", "star plus", "sony sab", "colors ", "republic", "wion", "abp ", "sun tv", "times now", "news18"), listOf(".co.in/", ".in/")),
        CountryDef("TH", "🇹🇭", "泰国", "Thailand", listOf("thailand", "thai", "th:", "[th]", "(th)", "thai pbs", "thairath", "ch3", "ch7", "mcot", "one31", "workpoint", "pptv", "amari", "nation tv"), listOf(".co.th/", ".th/")),
        CountryDef("VN", "🇻🇳", "越南", "Vietnam", listOf("vietnam", "vn:", "[vn]", "(vn)", "vtv", "htv", "vtc", "thvl", "antv", "qpv", "vnews"), listOf(".com.vn/", ".vn/")),
        CountryDef("ID", "🇮🇩", "印尼", "Indonesia", listOf("indonesia", "id:", "[id]", "(id)", "tvri", "rcti", "sctv", "indosiar", "trans tv", "trans7", "metro tv", "kompas", "tvone", "antv id", "net tv", "mnctv", "gtv", "inews"), listOf(".co.id/", ".id/")),
        CountryDef("PH", "🇵🇭", "菲律宾", "Philippines", listOf("philippines", "filipino", "ph:", "[ph]", "(ph)", "abs-cbn", "gma ", "tv5 ph", "ptv ", "anc ", "kapamilya", "net 25"), listOf(".com.ph/", ".ph/")),
        CountryDef("BR", "🇧🇷", "巴西", "Brazil", listOf("brazil", "brasil", "br:", "[br]", "(br)", "globo", "sbt", "record tv", "band ", "rede tv", "redetv", "cultura", "jovem pan", "cnn brasil", "tv brasil"), listOf(".com.br/", ".br/")),
        CountryDef("MX", "🇲🇽", "墨西哥", "Mexico", listOf("mexico", "méxico", "mx:", "[mx]", "(mx)", "las estrellas", "azteca", "imagen tv", "milenio", "canal once", "canal 22", "foro tv", "multimedios", "televisa"), listOf(".com.mx/", ".mx/")),
        CountryDef("AR", "🇦🇷", "阿根廷", "Argentina", listOf("argentina", "ar:", "[ar]", "(ar)", "telefe", "eltrece", "el trece", "todo noticias", "tn ", "c5n", "a24", "cronica", "tv publica", "américa tv", "canal 26"), listOf(".com.ar/", ".ar/")),
        CountryDef("AE", "🇦🇪", "阿联酋/中东", "Middle East", listOf("al jazeera", "al arabiya", "al hadath", "dubai", "abu dhabi", "sharjah", "mbc ", "rotana", "sky news arabia", "asharq", "saudi", "qatar", "kuwait", "oman", "bahrain", "ae:", "[ae]", "(ae)"), listOf(".ae/", ".sa/", ".qa/")),
        CountryDef("IL", "🇮🇱", "以色列", "Israel", listOf("israel", "il:", "[il]", "(il)", "kan 11", "keshet", "reshet", "i24news", "channel 12", "channel 13", "channel 14"), listOf(".co.il/", ".il/")),
        CountryDef("IE", "🇮🇪", "爱尔兰", "Ireland", listOf("ireland", "irish", "ie:", "[ie]", "(ie)", "rte ", "rté", "tg4", "virgin media ie"), listOf(".ie/")),
        CountryDef("NZ", "🇳🇿", "新西兰", "New Zealand", listOf("new zealand", "nz:", "[nz]", "(nz)", "tvnz", "three nz", "whakaata", "maori"), listOf(".co.nz/", ".nz/")),
        CountryDef("ZA", "🇿🇦", "南非", "South Africa", listOf("south africa", "za:", "[za]", "(za)", "sabc", "enca", "newzroom", "etv za"), listOf(".co.za/", ".za/")),
        CountryDef("CZ", "🇨🇿", "捷克", "Czechia", listOf("czech", "cz:", "[cz]", "(cz)", "ct1", "ct2", "ct24", "čt", "nova cz", "prima ", "barrandov"), listOf(".cz/")),
        CountryDef("RO", "🇷🇴", "罗马尼亚", "Romania", listOf("romania", "ro:", "[ro]", "(ro)", "tvr ", "pro tv", "antena 1", "digi 24", "kanal d ro", "romania tv"), listOf(".ro/")),
        CountryDef("HU", "🇭🇺", "匈牙利", "Hungary", listOf("hungary", "hu:", "[hu]", "(hu)", "m1 hu", "m2 hu", "duna", "hir tv", "atv hu", "rtl klub"), listOf(".hu/")),
        CountryDef("CL", "🇨🇱", "智利", "Chile", listOf("chile", "cl:", "[cl]", "(cl)", "tvn cl", "mega cl", "chilevision", "canal 13 cl", "24 horas cl"), listOf(".cl/")),
        CountryDef("CO", "🇨🇴", "哥伦比亚", "Colombia", listOf("colombia", "co:", "[co]", "(co)", "caracol", "rcn ", "señal colombia", "citytv co", "ntn24"), listOf(".com.co/", ".co/")),
        CountryDef("PE", "🇵🇪", "秘鲁", "Peru", listOf("peru", "perú", "pe:", "[pe]", "(pe)", "america tv pe", "latina pe", "panamericana", "tv peru", "willax", "exitosa"), listOf(".com.pe/", ".pe/")),
    )

    private val COUNTRY_BY_CODE: Map<String, CountryDef> = COUNTRIES.associateBy { it.code }
    private val TVG_ISO_REGEX = Regex("\\.([a-zA-Z]{2})(?:@|$|\\s)")
    private val PREFIX_ISO_REGEX = Regex("^(?:\\[|\\()?([A-Z]{2})(?:\\]|\\)|:|\\s*[-|])\\s+")

    private data class SemanticRule(val id: String, val labelRes: Int, val predicate: (Channel) -> Boolean)

    private val CHINESE_RULES = listOf(
        SemanticRule(ID_CN_CCTV, R.string.filter_cctv) { containsAny(it.name, CN_CCTV_KW) },
        SemanticRule(ID_CN_SAT, R.string.filter_satellite) { containsAny(it.name, CN_SAT_KW) },
        SemanticRule(ID_CN_NEWS, R.string.filter_news) { containsAny(it.name, CN_NEWS_KW) },
        SemanticRule(ID_CN_GEN, R.string.filter_general) { containsAny(it.name, CN_GEN_KW) },
        SemanticRule(ID_CN_MOVIES, R.string.filter_movies) { containsAny(it.name, CN_MOVIES_KW) },
        SemanticRule(ID_CN_SPORTS, R.string.filter_sports) { containsAny(it.name, CN_SPORTS_KW) },
        SemanticRule(ID_CN_ANIME, R.string.filter_anime) { containsAny(it.name, CN_ANIME_KW) },
        SemanticRule(ID_CN_MUSIC, R.string.filter_music) { containsAny(it.name, CN_MUSIC_KW) },
        SemanticRule(ID_CN_DOC, R.string.filter_doc) { containsAny(it.name, CN_DOC_KW) },
    )

    private val US_RULES = listOf(
        SemanticRule(ID_US_NETWORKS, R.string.filter_us_networks) { isUsNetwork(it) },
        SemanticRule(ID_US_NEWS, R.string.filter_news) { containsAny(it.name, US_NEWS_KW) },
        SemanticRule(ID_US_SPORTS, R.string.filter_sports) { containsAny(it.name, US_SPORTS_KW) },
        SemanticRule(ID_US_MOVIES, R.string.filter_movies) { containsAny(it.name, US_MOVIES_KW) },
        SemanticRule(ID_US_DOCS, R.string.filter_doc) { containsAny(it.name, US_DOCS_KW) },
        SemanticRule(ID_US_ENT, R.string.filter_us_entertainment) { containsAny(it.name, US_ENT_KW) },
        SemanticRule(ID_US_KIDS, R.string.filter_anime) { containsAny(it.name, US_KIDS_KW) },
        SemanticRule(ID_US_MUSIC, R.string.filter_music) { containsAny(it.name, US_MUSIC_KW) },
        SemanticRule(ID_US_SPANISH, R.string.filter_us_spanish) { containsAny(it.name, US_SPANISH_KW) },
        SemanticRule(ID_US_LOCAL, R.string.filter_us_local) { isUsLocalStation(it) },
    )

    private val INTL_SINGLE_RULES = listOf(
        SemanticRule(ID_US_NEWS, R.string.filter_news) { containsAny(it.name, US_NEWS_KW) || containsAny(it.name, CN_NEWS_KW) },
        SemanticRule(ID_US_SPORTS, R.string.filter_sports) { containsAny(it.name, US_SPORTS_KW) || containsAny(it.name, CN_SPORTS_KW) },
        SemanticRule(ID_US_MOVIES, R.string.filter_movies) { containsAny(it.name, US_MOVIES_KW) || containsAny(it.name, CN_MOVIES_KW) },
        SemanticRule(ID_US_DOCS, R.string.filter_doc) { containsAny(it.name, US_DOCS_KW) || containsAny(it.name, CN_DOC_KW) },
        SemanticRule(ID_US_ENT, R.string.filter_us_entertainment) { containsAny(it.name, US_ENT_KW) },
        SemanticRule(ID_US_KIDS, R.string.filter_anime) { containsAny(it.name, US_KIDS_KW) || containsAny(it.name, CN_ANIME_KW) },
        SemanticRule(ID_US_MUSIC, R.string.filter_music) { containsAny(it.name, US_MUSIC_KW) || containsAny(it.name, CN_MUSIC_KW) },
    )

    private val ALL_SEMANTIC_RULES: Map<String, SemanticRule> =
        (CHINESE_RULES + US_RULES + INTL_SINGLE_RULES).associateBy { it.id }

    private fun containsAny(text: String, keywords: List<String>): Boolean {
        val padded = " ${text.lowercase()} "
        for (k in keywords) {
            if (padded.contains(k)) return true
        }
        return false
    }

    private fun isHd(ch: Channel): Boolean {
        val lower = ch.name.lowercase()
        return lower.endsWith("hd") || containsAny(lower, HD_KEYWORDS)
    }

    private fun isUsNetwork(ch: Channel): Boolean {
        val n = ch.name.trim()
        val lower = n.lowercase()
        if (lower == "abc" || lower == "cbs" || lower == "nbc" || lower == "fox" || lower == "pbs" || lower == "cw") return true
        return containsAny(n, US_NETWORKS_KW)
    }

    private fun isUsLocalStation(ch: Channel): Boolean {
        if (US_CALLSIGN_REGEX.containsMatchIn(ch.name)) return true
        return containsAny(ch.name, US_LOCAL_CITIES)
    }

    private fun normalizeIsoCode(raw: String): String {
        val u = raw.uppercase(Locale.US)
        return if (u == "GB") "UK" else u
    }

    /**
     * Multi-signal country code detector:
     * 1. tvg-id ISO suffix (e.g. "BBCNews.uk", "ZDF.de@HD") — highest precision
     * 2. Channel name ISO prefix (e.g. "[UK] BBC", "FR: TF1", "DE - ARD")
     * 3. National broadcaster / country keywords in channel name
     * 4. Stream URL country-code TLD (e.g. ".co.uk/", ".de/", ".fr/")
     */
    fun detectCountryCode(ch: Channel): String? {
        // 1. tvg-id suffix
        val tvg = ch.tvgId
        if (!tvg.isNullOrBlank()) {
            val m = TVG_ISO_REGEX.find(tvg)
            if (m != null) {
                val code = normalizeIsoCode(m.groupValues[1])
                if (COUNTRY_BY_CODE.containsKey(code)) return code
            }
        }
        // 2. Name ISO prefix
        val trimmedName = ch.name.trim()
        val pm = PREFIX_ISO_REGEX.find(trimmedName)
        if (pm != null) {
            val code = normalizeIsoCode(pm.groupValues[1])
            if (COUNTRY_BY_CODE.containsKey(code)) return code
        }
        // 3. Name keywords
        val paddedName = " ${trimmedName.lowercase()} "
        for (c in COUNTRIES) {
            for (k in c.nameKeywords) {
                if (paddedName.contains(k)) return c.code
            }
        }
        // 4. URL TLD hint
        val lowerUrl = ch.url.lowercase()
        for (c in COUNTRIES) {
            for (tld in c.urlTlds) {
                if (lowerUrl.contains(tld)) return c.code
            }
        }
        return null
    }

    private fun isUsGroup(groupName: String?, list: List<Channel>): Boolean {
        val g = groupName?.trim()?.lowercase().orEmpty()
        if (g == "us" || g == "usa" || US_GROUP_KEYWORDS.any { g.contains(it) }) return true
        if (g.isNotBlank() && CHINESE_GROUP_KEYWORDS.any { g.contains(it) }) return false
        if (list.size >= 20) {
            val sample = list.take(60)
            val usHits = sample.count { detectCountryCode(it) == "US" || US_CALLSIGN_REGEX.containsMatchIn(it.name) }
            if (usHits >= sample.size * 0.55) return true
        }
        return false
    }

    private fun isMultiCountryGroup(groupName: String?, list: List<Channel>): Boolean {
        val g = groupName?.trim()?.lowercase().orEmpty()
        if (g.isNotBlank() && MULTI_COUNTRY_GROUP_KEYWORDS.any { g.contains(it) }) return true
        // Also auto-detect mixed-country groups even when unnamed or custom-named
        if (groupName == null || g.isBlank() || list.size >= 30) {
            val sample = if (list.size > 120) list.take(120) else list
            val counts = HashMap<String, Int>()
            sample.forEach { ch ->
                detectCountryCode(ch)?.let { code -> counts[code] = (counts[code] ?: 0) + 1 }
            }
            val qualifyingCountries = counts.values.count { it >= 2 }
            val matchedTotal = counts.values.sum()
            if (qualifyingCountries >= 3 && matchedTotal >= sample.size * 0.25) return true
        }
        return false
    }

    private fun isChineseGroup(groupName: String?, list: List<Channel>): Boolean {
        val g = groupName?.trim()?.lowercase().orEmpty()
        if (g.isNotBlank() && CHINESE_GROUP_KEYWORDS.any { g.contains(it) }) return true
        val sample = list.take(40)
        val cjkHits = sample.count { ch -> ch.name.any { it in '\u4E00'..'\u9FFF' } }
        return cjkHits >= sample.size * 0.5
    }

    private fun countryLabel(code: String, isChineseUi: Boolean): String {
        val def = COUNTRY_BY_CODE[code] ?: return code
        return "${def.flag} ${if (isChineseUi) def.zhName else def.enName}"
    }

    /**
     * Build context-aware smart filters for [list] in [groupName].
     * Returns empty list when no filter bar should be shown.
     */
    fun buildOptions(
        groupName: String?,
        list: List<Channel>,
        locale: Locale = Locale.getDefault(),
    ): List<ChannelFilterOption> {
        val total = list.size
        if (total < MIN_LIST_FOR_FILTERS) return emptyList()

        val isZh = locale.language.startsWith("zh", ignoreCase = true)

        // ---- MODE 1: US Group (600+ US channels -> tailored US TV categories) ----
        if (isUsGroup(groupName, list)) {
            return buildCategoryOptions(list, US_RULES, addRangeFallback = total >= 60)
        }

        // ---- MODE 2: Multi-Country / "其他国家" / "International" -> Country sub-grouping ----
        if (isMultiCountryGroup(groupName, list)) {
            val byCountry = HashMap<String, Int>()
            var unmatched = 0
            list.forEach { ch ->
                val code = detectCountryCode(ch)
                if (code != null) {
                    byCountry[code] = (byCountry[code] ?: 0) + 1
                } else {
                    unmatched++
                }
            }
            val validCountries = byCountry.entries
                .filter { it.value >= 2 }
                .sortedByDescending { it.value }
                .take(24)

            if (validCountries.size >= 2) {
                val out = ArrayList<ChannelFilterOption>(validCountries.size + 4)
                out.add(ChannelFilterOption(ID_ALL, labelRes = R.string.filter_all, count = total))
                validCountries.forEach { (code, cnt) ->
                    out.add(
                        ChannelFilterOption(
                            id = "$ID_COUNTRY_PREFIX$code",
                            rawLabel = countryLabel(code, isZh),
                            count = cnt,
                        )
                    )
                }
                val covered = validCountries.sumOf { it.value }
                val remainder = total - covered
                if (remainder >= 2) {
                    out.add(
                        ChannelFilterOption(
                            id = ID_COUNTRY_OTHER,
                            labelRes = R.string.filter_other_region,
                            count = remainder,
                        )
                    )
                }
                return out
            }
        }

        // ---- MODE 3: Chinese / Greater China Group -> 按省份分类（央视 / 卫视 / 各省市） ----
        if (isChineseGroup(groupName, list)) {
            val counts = HashMap<String, Int>()
            var unmatched = 0
            list.forEach { ch ->
                val pid = detectChinaProvince(ch)
                if (pid != null) counts[pid] = (counts[pid] ?: 0) + 1 else unmatched++
            }
            if (counts.isNotEmpty()) {
                val out = ArrayList<ChannelFilterOption>(counts.size + 2)
                out.add(ChannelFilterOption(ID_ALL, labelRes = R.string.filter_all, count = total))
                // 优先置顶央视与卫视，其余省份按频道数降序排列
                listOf("CCTV", "SAT").forEach { topId ->
                    val cnt = counts[topId] ?: 0
                    val rule = PROVINCE_BY_ID[topId]
                    if (cnt > 0 && rule != null) {
                        out.add(ChannelFilterOption("$ID_PROV_PREFIX$topId", rawLabel = rule.label, count = cnt))
                    }
                }
                counts.entries
                    .filter { it.key != "CCTV" && it.key != "SAT" }
                    .sortedByDescending { it.value }
                    .forEach { (pid, cnt) ->
                        val rule = PROVINCE_BY_ID[pid] ?: return@forEach
                        out.add(ChannelFilterOption("$ID_PROV_PREFIX$pid", rawLabel = rule.label, count = cnt))
                    }
                if (unmatched > 0) {
                    out.add(ChannelFilterOption(ID_PROV_OTHER, rawLabel = "其他地区", count = unmatched))
                }
                return out
            }
            return buildCategoryOptions(list, CHINESE_RULES, addRangeFallback = total >= 60)
        }

        // ---- MODE 4: Single Non-US Foreign Country Group ----
        return buildCategoryOptions(list, INTL_SINGLE_RULES, addRangeFallback = total >= 60)
    }

    private fun buildCategoryOptions(
        list: List<Channel>,
        rules: List<SemanticRule>,
        addRangeFallback: Boolean,
    ): List<ChannelFilterOption> {
        val total = list.size
        val candidates = ArrayList<ChannelFilterOption>(12)

        val semanticMatches = rules.mapNotNull { rule ->
            val cnt = list.count(rule.predicate)
            if (cnt >= 2 && cnt < total - 1) {
                ChannelFilterOption(rule.id, labelRes = rule.labelRes, count = cnt)
            } else null
        }.sortedByDescending { it.count }
        candidates.addAll(semanticMatches)

        val hdCount = list.count { isHd(it) }
        if (hdCount >= 2 && hdCount < total - 1) {
            candidates.add(ChannelFilterOption(ID_HD, labelRes = R.string.filter_hd, count = hdCount))
        }

        if (addRangeFallback && candidates.size < 2) {
            var start = 0
            while (start < total && candidates.size < 10) {
                val end = minOf(start + RANGE_BUCKET_SIZE, total)
                candidates.add(
                    ChannelFilterOption(
                        id = "$ID_RANGE_PREFIX${start}_$end",
                        rawLabel = "${start + 1}–$end",
                        count = end - start,
                    )
                )
                start = end
            }
        }

        if (candidates.isEmpty()) return emptyList()

        return buildList(candidates.size + 1) {
            add(ChannelFilterOption(ID_ALL, labelRes = R.string.filter_all, count = total))
            addAll(candidates)
        }
    }

    fun apply(
        list: List<Channel>,
        filterId: String,
        options: List<ChannelFilterOption> = emptyList(),
    ): List<Channel> {
        if (filterId == ID_ALL || filterId.isBlank()) return list
        if (filterId == ID_COUNTRY_OTHER) {
            val shownCodes = options.mapNotNull { opt ->
                if (opt.id.startsWith(ID_COUNTRY_PREFIX)) opt.id.removePrefix(ID_COUNTRY_PREFIX) else null
            }.toHashSet()
            return list.filter { ch ->
                val code = detectCountryCode(ch)
                code == null || !shownCodes.contains(code)
            }
        }
        if (filterId.startsWith(ID_PROV_PREFIX)) {
            val pid = filterId.removePrefix(ID_PROV_PREFIX)
            return list.filter { detectChinaProvince(it) == pid }
        }
        if (filterId == ID_PROV_OTHER) {
            return list.filter { detectChinaProvince(it) == null }
        }
        if (filterId.startsWith(ID_COUNTRY_PREFIX)) {
            val target = filterId.removePrefix(ID_COUNTRY_PREFIX)
            return list.filter { detectCountryCode(it) == target }
        }
        if (filterId.startsWith(ID_RANGE_PREFIX)) {
            val parts = filterId.removePrefix(ID_RANGE_PREFIX).split("_")
            val s = parts.getOrNull(0)?.toIntOrNull() ?: return list
            val e = parts.getOrNull(1)?.toIntOrNull() ?: return list
            return if (s in 0 until list.size) list.subList(s, minOf(e, list.size)) else list
        }
        return when (filterId) {
            ID_HD -> list.filter { isHd(it) }
            else -> {
                val rule = ALL_SEMANTIC_RULES[filterId] ?: return list
                list.filter(rule.predicate)
            }
        }
    }
}
