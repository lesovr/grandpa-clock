package com.grandpa.clockwidget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {

    private var layoutMode = WidgetPrefs.LAYOUT_SPLIT
    private var timeSp = 58f
    private var dateSp = 21f
    private var weatherSp = 20f
    private var selectedTheme = WidgetPrefs.THEME_TRANSPARENT
    private var cityName = "枣阳"
    private var cityLat = 32.1286
    private var cityLon = 112.7581

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    private lateinit var previewSplitRoot: LinearLayout
    private lateinit var previewSplitTime: TextView
    private lateinit var previewSplitSolar: TextView
    private lateinit var previewSplitLunar: TextView
    private lateinit var previewSplitWeather: TextView
    private lateinit var previewDivider: View

    private lateinit var previewStackedRoot: LinearLayout
    private lateinit var previewStackedTime: TextView
    private lateinit var previewStackedSolar: TextView
    private lateinit var previewStackedLunar: TextView
    private lateinit var previewStackedWeather: TextView

    private lateinit var tvTimeLabel: TextView
    private lateinit var tvDateLabel: TextView
    private lateinit var tvWeatherLabel: TextView
    private lateinit var seekTime: SeekBar
    private lateinit var seekDate: SeekBar
    private lateinit var seekWeather: SeekBar
    private lateinit var tvCityStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        loadSavedPrefs()
        bindViews()
        setupControls()
        updatePreview()
    }

    private fun loadSavedPrefs() {
        layoutMode = WidgetPrefs.getLayoutMode(this)
        timeSp = WidgetPrefs.getTimeSizeSp(this)
        dateSp = WidgetPrefs.getDateSizeSp(this)
        weatherSp = WidgetPrefs.getWeatherSizeSp(this)
        selectedTheme = WidgetPrefs.getTheme(this)
        cityName = WidgetPrefs.getCityName(this)
        cityLat = WidgetPrefs.getCityLat(this)
        cityLon = WidgetPrefs.getCityLon(this)
    }

    private fun bindViews() {
        previewSplitRoot = findViewById(R.id.preview_split_root)
        previewSplitTime = findViewById(R.id.preview_split_time)
        previewSplitSolar = findViewById(R.id.preview_split_solar)
        previewSplitLunar = findViewById(R.id.preview_split_lunar)
        previewSplitWeather = findViewById(R.id.preview_split_weather)
        previewDivider = findViewById(R.id.preview_divider)

        previewStackedRoot = findViewById(R.id.preview_stacked_root)
        previewStackedTime = findViewById(R.id.preview_stacked_time)
        previewStackedSolar = findViewById(R.id.preview_stacked_solar)
        previewStackedLunar = findViewById(R.id.preview_stacked_lunar)
        previewStackedWeather = findViewById(R.id.preview_stacked_weather)

        tvTimeLabel = findViewById(R.id.tv_time_size_label)
        tvDateLabel = findViewById(R.id.tv_date_size_label)
        tvWeatherLabel = findViewById(R.id.tv_weather_size_label)
        seekTime = findViewById(R.id.seek_time_size)
        seekDate = findViewById(R.id.seek_date_size)
        seekWeather = findViewById(R.id.seek_weather_size)
        tvCityStatus = findViewById(R.id.tv_city_status)
    }

    private fun setupControls() {
        val rgLayout = findViewById<RadioGroup>(R.id.rg_layout)
        rgLayout.check(
            when (layoutMode) {
                WidgetPrefs.LAYOUT_STACKED -> R.id.rb_layout_stacked
                WidgetPrefs.LAYOUT_CENTERED -> R.id.rb_layout_centered
                else -> R.id.rb_layout_split
            }
        )
        rgLayout.setOnCheckedChangeListener { _, checkedId ->
            layoutMode = when (checkedId) {
                R.id.rb_layout_stacked -> WidgetPrefs.LAYOUT_STACKED
                R.id.rb_layout_centered -> WidgetPrefs.LAYOUT_CENTERED
                else -> WidgetPrefs.LAYOUT_SPLIT
            }
            updatePreview()
        }

        val rgTheme = findViewById<RadioGroup>(R.id.rg_theme)
        when (selectedTheme) {
            WidgetPrefs.THEME_DARK -> rgTheme.check(R.id.rb_theme_dark)
            WidgetPrefs.THEME_LIGHT -> rgTheme.check(R.id.rb_theme_light)
            WidgetPrefs.THEME_WARM -> rgTheme.check(R.id.rb_theme_warm)
            else -> rgTheme.check(R.id.rb_theme_transparent)
        }
        rgTheme.setOnCheckedChangeListener { _, checkedId ->
            selectedTheme = when (checkedId) {
                R.id.rb_theme_dark -> WidgetPrefs.THEME_DARK
                R.id.rb_theme_light -> WidgetPrefs.THEME_LIGHT
                R.id.rb_theme_warm -> WidgetPrefs.THEME_WARM
                else -> WidgetPrefs.THEME_TRANSPARENT
            }
            updatePreview()
        }

        findViewById<Button>(R.id.btn_preset_large).setOnClickListener {
            applyFontPreset(50f, 19f, 18f)
        }
        findViewById<Button>(R.id.btn_preset_xlarge).setOnClickListener {
            applyFontPreset(58f, 22f, 21f)
        }
        findViewById<Button>(R.id.btn_preset_huge).setOnClickListener {
            applyFontPreset(72f, 28f, 26f)
        }

        seekTime.progress = (timeSp - 40f).toInt().coerceIn(0, 44)
        seekDate.progress = (dateSp - 16f).toInt().coerceIn(0, 22)
        seekWeather.progress = (weatherSp - 16f).toInt().coerceIn(0, 22)

        seekTime.setOnSeekBarChangeListener(simpleSeekListener { p ->
            timeSp = 40f + p
            updatePreview()
        })
        seekDate.setOnSeekBarChangeListener(simpleSeekListener { p ->
            dateSp = 16f + p
            updatePreview()
        })
        seekWeather.setOnSeekBarChangeListener(simpleSeekListener { p ->
            weatherSp = 16f + p
            updatePreview()
        })

        val spinner = findViewById<Spinner>(R.id.spinner_city)
        val names = WeatherRepository.PRESET_CITIES.map { it.name }
        spinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
        val idx = names.indexOf(cityName)
        if (idx >= 0) spinner.setSelection(idx)

        var firstSpinnerCall = true
        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                if (firstSpinnerCall) {
                    firstSpinnerCall = false
                    return
                }
                val opt = WeatherRepository.PRESET_CITIES[pos]
                cityName = opt.name
                cityLat = opt.lat
                cityLon = opt.lon
                tvCityStatus.text = "当前城市：$cityName"
                updatePreview()
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val etCity = findViewById<EditText>(R.id.et_custom_city)
        findViewById<Button>(R.id.btn_search_city).setOnClickListener {
            val query = etCity.text.toString().trim()
            if (query.isEmpty()) {
                Toast.makeText(this, "请输入城市或区县名称", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            tvCityStatus.text = "正在查找「$query」..."
            CoroutineScope(Dispatchers.IO).launch {
                val found = WeatherRepository.searchCityByName(query)
                withContext(Dispatchers.Main) {
                    if (found != null) {
                        cityName = found.name
                        cityLat = found.lat
                        cityLon = found.lon
                        tvCityStatus.text = "已定位到：${found.name}"
                        updatePreview()
                        Toast.makeText(this@MainActivity, "已切换到 ${found.name}", Toast.LENGTH_SHORT).show()
                    } else {
                        tvCityStatus.text = "未找到「$query」，请换个城市名试试"
                    }
                }
            }
        }

        findViewById<Button>(R.id.btn_save_and_apply).setOnClickListener {
            WidgetPrefs.saveSettings(
                this, layoutMode, timeSp, dateSp, weatherSp, selectedTheme, cityName, cityLat, cityLon
            )
            WeatherSyncWorker.schedule(this)
            GrandpaWidgetProvider.updateAllWidgets(this)
            GrandpaWidgetProvider.refreshWeatherAsync(this)

            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                setResult(RESULT_OK, resultValue)
                finish()
            } else {
                Toast.makeText(this, "已保存！桌面卡片已更新", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun applyFontPreset(t: Float, d: Float, w: Float) {
        timeSp = t
        dateSp = d
        weatherSp = w
        seekTime.progress = (t - 40f).toInt().coerceIn(0, 44)
        seekDate.progress = (d - 16f).toInt().coerceIn(0, 22)
        seekWeather.progress = (w - 16f).toInt().coerceIn(0, 22)
        updatePreview()
    }

    private fun updatePreview() {
        val today = LocalDate.now()
        val nowStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        val lunar = LunarCalendar.fromSolar(today)
        val weatherStr = "$cityName 晴 18° (9°~20°)"

        val isStacked = layoutMode != WidgetPrefs.LAYOUT_SPLIT
        val isCentered = layoutMode == WidgetPrefs.LAYOUT_CENTERED
        previewSplitRoot.visibility = if (isStacked) View.GONE else View.VISIBLE
        previewStackedRoot.visibility = if (isStacked) View.VISIBLE else View.GONE
        val alignGravity = if (isCentered) Gravity.CENTER_HORIZONTAL else Gravity.START
        previewStackedTime.gravity = alignGravity
        previewStackedSolar.gravity = alignGravity
        previewStackedLunar.gravity = alignGravity
        previewStackedWeather.gravity = alignGravity

        previewSplitTime.text = nowStr
        previewSplitSolar.text = LunarCalendar.formatSolarCompact(today)
        previewSplitLunar.text = lunar.formatCompact()
        previewSplitWeather.text = weatherStr

        previewStackedTime.text = nowStr
        previewStackedSolar.text = LunarCalendar.formatSolarFull(today)
        previewStackedLunar.text = lunar.formatFull()
        previewStackedWeather.text = weatherStr

        val activeRoot = if (isStacked) previewStackedRoot else previewSplitRoot
        val activeTime = if (isStacked) previewStackedTime else previewSplitTime
        val activeSolar = if (isStacked) previewStackedSolar else previewSplitSolar
        val activeLunar = if (isStacked) previewStackedLunar else previewSplitLunar
        val activeWeather = if (isStacked) previewStackedWeather else previewSplitWeather

        activeTime.setTextSize(TypedValue.COMPLEX_UNIT_SP, timeSp)
        activeSolar.setTextSize(TypedValue.COMPLEX_UNIT_SP, dateSp)
        activeLunar.setTextSize(TypedValue.COMPLEX_UNIT_SP, dateSp)
        activeWeather.setTextSize(TypedValue.COMPLEX_UNIT_SP, weatherSp)

        tvTimeLabel.text = "时间字号：${timeSp.toInt()}"
        tvDateLabel.text = "阳历/阴历字号：${dateSp.toInt()}"
        tvWeatherLabel.text = "天气字号：${weatherSp.toInt()}"
        tvCityStatus.text = "当前城市：$cityName"

        when (selectedTheme) {
            WidgetPrefs.THEME_DARK -> {
                activeRoot.setBackgroundResource(R.drawable.widget_bg_dark)
                activeTime.setTextColor(Color.parseColor("#FFFFFF"))
                activeSolar.setTextColor(Color.parseColor("#F8FAFC"))
                activeLunar.setTextColor(Color.parseColor("#FDE047"))
                activeWeather.setTextColor(Color.parseColor("#7DD3FC"))
                previewDivider.setBackgroundColor(Color.parseColor("#66FFFFFF"))
            }
            WidgetPrefs.THEME_LIGHT -> {
                activeRoot.setBackgroundResource(R.drawable.widget_bg_light)
                activeTime.setTextColor(Color.parseColor("#000000"))
                activeSolar.setTextColor(Color.parseColor("#111827"))
                activeLunar.setTextColor(Color.parseColor("#B91C1C"))
                activeWeather.setTextColor(Color.parseColor("#0369A1"))
                previewDivider.setBackgroundColor(Color.parseColor("#66000000"))
            }
            WidgetPrefs.THEME_WARM -> {
                activeRoot.setBackgroundResource(R.drawable.widget_bg_warm)
                activeTime.setTextColor(Color.parseColor("#1C1917"))
                activeSolar.setTextColor(Color.parseColor("#292524"))
                activeLunar.setTextColor(Color.parseColor("#9A3412"))
                activeWeather.setTextColor(Color.parseColor("#1D4ED8"))
                previewDivider.setBackgroundColor(Color.parseColor("#669A3412"))
            }
            else -> {
                activeRoot.setBackgroundResource(R.drawable.widget_bg_transparent)
                activeTime.setTextColor(Color.parseColor("#FFFFFF"))
                activeSolar.setTextColor(Color.parseColor("#FFFFFF"))
                activeLunar.setTextColor(Color.parseColor("#FFFFFF"))
                activeWeather.setTextColor(Color.parseColor("#FFFFFF"))
                previewDivider.setBackgroundColor(Color.parseColor("#B3FFFFFF"))
            }
        }
    }

    private fun simpleSeekListener(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) onChange(progress)
        }
        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    }
}
