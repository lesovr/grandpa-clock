package com.grandpa.clockwidget

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * 优先使用中国中央气象台 (nmc.cn) 国内官方实况数据（与华为天气/中国天气网最接近），
 * 若接口波动或未匹配到站号，自动无缝回退到 Open-Meteo。
 */
object WeatherRepository {

    data class CityOption(val name: String, val lat: Double, val lon: Double)

    private val nmcStationCache = ConcurrentHashMap<String, String>()

    val PRESET_CITIES = listOf(
        CityOption("枣阳", 32.1286, 112.7581),
        CityOption("襄阳", 32.0089, 112.1225),
        CityOption("武汉", 30.5928, 114.3055),
        CityOption("北京", 39.9042, 116.4074),
        CityOption("上海", 31.2304, 121.4737),
        CityOption("广州", 23.1291, 113.2644),
        CityOption("深圳", 22.5431, 114.0579),
        CityOption("成都", 30.5728, 104.0668),
        CityOption("杭州", 30.2741, 120.1551),
        CityOption("南京", 32.0603, 118.7969),
        CityOption("西安", 34.3416, 108.9398),
        CityOption("重庆", 29.4316, 106.9123),
        CityOption("天津", 39.3434, 117.3616),
        CityOption("苏州", 31.2989, 120.5853),
        CityOption("郑州", 34.7466, 113.6253),
        CityOption("长沙", 28.2282, 112.9388),
        CityOption("青岛", 36.0671, 120.3826),
        CityOption("济南", 36.6512, 117.1201),
        CityOption("沈阳", 41.8057, 123.4315),
        CityOption("哈尔滨", 45.8038, 126.5349),
        CityOption("昆明", 24.8801, 102.8329),
        CityOption("福州", 26.0745, 119.2965),
        CityOption("厦门", 24.4798, 118.0894),
        CityOption("合肥", 31.8206, 117.2272),
        CityOption("南昌", 28.6829, 115.8582),
        CityOption("太原", 37.8706, 112.5489),
        CityOption("石家庄", 38.0428, 114.5149),
        CityOption("长春", 43.8171, 125.3235),
        CityOption("大连", 38.9140, 121.6147),
        CityOption("宁波", 29.8683, 121.5440),
        CityOption("贵阳", 26.6470, 106.6302),
        CityOption("南宁", 22.8170, 108.3665),
        CityOption("海口", 20.0440, 110.1999),
        CityOption("兰州", 36.0611, 103.8343),
        CityOption("呼和浩特", 40.8426, 111.7492),
        CityOption("乌鲁木齐", 43.8256, 87.6168)
    )

    fun fetchWeatherSummary(cityName: String, lat: Double, lon: Double): String? {
        // 1. 优先尝试中国中央气象台 (nmc.cn) 国内实况源
        fetchFromNmc(cityName)?.let { return it }
        // 2. 兜底 Open-Meteo
        return fetchFromOpenMeteo(cityName, lat, lon)
    }

    private fun fetchFromNmc(cityName: String): String? {
        return try {
            val clean = cityName.trim().removeSuffix("市").removeSuffix("县").removeSuffix("区")
            val stationId = findNmcStationId(clean) ?: return null
            val urlStr = "https://www.nmc.cn/rest/weather?stationid=$stationId&_=${System.currentTimeMillis()}"
            val jsonStr = httpGet(urlStr) ?: return null
            val root = JSONObject(jsonStr)
            val data = root.optJSONObject("data") ?: return null
            val real = data.optJSONObject("real") ?: return null
            val weatherObj = real.optJSONObject("weather") ?: return null

            val tempRaw = weatherObj.optDouble("temperature", 9999.0)
            if (tempRaw > 100.0 || tempRaw < -100.0) return null
            val tempNow = tempRaw.roundToInt()

            var info = weatherObj.optString("info", "").trim()
            if (info.isEmpty() || info == "9999") info = "多云"

            // 解析今日最高/最低气温
            var maxTemp: Int? = null
            var minTemp: Int? = null
            val predict = data.optJSONObject("predict")
            val details = predict?.optJSONArray("detail")
            if (details != null && details.length() > 0) {
                val today = details.getJSONObject(0)
                val dayTemp = today.optJSONObject("day")?.optJSONObject("weather")?.optString("temperature", "")?.toDoubleOrNull()
                val nightTemp = today.optJSONObject("night")?.optJSONObject("weather")?.optString("temperature", "")?.toDoubleOrNull()
                val valid = listOfNotNull(dayTemp, nightTemp).filter { it in -90.0..90.0 }
                if (valid.size == 2) {
                    maxTemp = valid.max().roundToInt()
                    minTemp = valid.min().roundToInt()
                }
            }

            // 如果 predict 第一天白天已过期（出现 9999），尝试从 tempchart 兜底今日高低温
            if (maxTemp == null || minTemp == null) {
                val chart = data.optJSONArray("tempchart")
                if (chart != null && chart.length() > 0) {
                    for (i in 0 until minOf(chart.length(), 8)) {
                        val item = chart.getJSONObject(i)
                        val hi = item.optDouble("max_temp", 9999.0)
                        val lo = item.optDouble("min_temp", 9999.0)
                        if (hi in -90.0..90.0 && lo in -90.0..90.0) {
                            maxTemp = hi.roundToInt()
                            minTemp = lo.roundToInt()
                            break
                        }
                    }
                }
            }

            if (maxTemp != null && minTemp != null) {
                "$cityName $info ${tempNow}° (${minTemp}°~${maxTemp}°)"
            } else {
                "$cityName $info ${tempNow}°"
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun findNmcStationId(cleanCity: String): String? {
        nmcStationCache[cleanCity]?.let { return it }

        // 先查湖北省（优先秒出枣阳、襄阳、武汉），再遍历全国省份
        val priorityProvinces = mutableListOf("AHB")
        val allProvincesJson = httpGet("https://www.nmc.cn/rest/province/all")
        if (allProvincesJson != null) {
            try {
                val arr = JSONArray(allProvincesJson)
                for (i in 0 until arr.length()) {
                    val code = arr.getJSONObject(i).optString("code", "")
                    if (code.isNotEmpty() && code !in priorityProvinces) {
                        priorityProvinces.add(code)
                    }
                }
            } catch (_: Exception) {}
        }

        for (provCode in priorityProvinces) {
            val citiesJson = httpGet("https://www.nmc.cn/rest/province/$provCode") ?: continue
            try {
                val arr = JSONArray(citiesJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.optString("city", "").trim()
                    val code = obj.optString("code", "").trim()
                    if (code.isNotEmpty() && (name == cleanCity || name.removeSuffix("市").removeSuffix("县").removeSuffix("区") == cleanCity)) {
                        nmcStationCache[cleanCity] = code
                        return code
                    }
                }
            } catch (_: Exception) {}
        }
        return null
    }

    private fun fetchFromOpenMeteo(cityName: String, lat: Double, lon: Double): String? {
        return try {
            val urlStr = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code" +
                "&daily=temperature_2m_max,temperature_2m_min" +
                "&timezone=Asia%2FShanghai&forecast_days=1"
            val jsonStr = httpGet(urlStr) ?: return null
            val root = JSONObject(jsonStr)
            val current = root.getJSONObject("current")
            val tempNow = current.getDouble("temperature_2m").roundToInt()
            val code = current.getInt("weather_code")

            val daily = root.getJSONObject("daily")
            val tempMax = daily.getJSONArray("temperature_2m_max").getDouble(0).roundToInt()
            val tempMin = daily.getJSONArray("temperature_2m_min").getDouble(0).roundToInt()

            val desc = mapWeatherCode(code)
            "$cityName $desc ${tempNow}° (${tempMin}°~${tempMax}°)"
        } catch (_: Exception) {
            null
        }
    }

    fun searchCityByName(rawQuery: String): CityOption? {
        val clean = rawQuery.trim()
        if (clean.isEmpty()) return null
        val stripped = clean.removeSuffix("市").removeSuffix("县").removeSuffix("区")
        PRESET_CITIES.firstOrNull { it.name == clean || it.name == stripped }?.let { return it }
        val candidates = listOf(clean, stripped).distinct().filter { it.isNotEmpty() }
        for (q in candidates) {
            queryGeocoding(q)?.let { return it }
        }
        return null
    }

    private fun queryGeocoding(query: String): CityOption? {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val urlStr = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=zh&format=json"
            val jsonStr = httpGet(urlStr) ?: return null
            val root = JSONObject(jsonStr)
            val results = root.optJSONArray("results") ?: return null
            if (results.length() == 0) return null
            val first = results.getJSONObject(0)
            CityOption(first.optString("name", query), first.getDouble("latitude"), first.getDouble("longitude"))
        } catch (_: Exception) {
            null
        }
    }

    private fun httpGet(urlStr: String): String? {
        val conn = URL(urlStr).openConnection() as HttpURLConnection
        return try {
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36")
            conn.connectTimeout = 6000
            conn.readTimeout = 6000
            if (conn.responseCode == 200) conn.inputStream.bufferedReader().use { it.readText() } else null
        } finally {
            conn.disconnect()
        }
    }

    private fun mapWeatherCode(code: Int): String = when (code) {
        0 -> "晴"
        1, 2 -> "多云"
        3 -> "阴"
        45, 48 -> "雾"
        51, 53, 55 -> "毛毛雨"
        61, 63 -> "小中雨"
        65 -> "大雨"
        66, 67 -> "冻雨"
        71, 73, 75, 77 -> "下雪"
        80, 81, 82 -> "阵雨"
        85, 86 -> "阵雪"
        95, 96, 99 -> "雷阵雨"
        else -> "多云"
    }
}
