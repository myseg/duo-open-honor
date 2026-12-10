package hu.aprofigyelo

import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private lateinit var settings: Settings
    private lateinit var state: AppState
    private lateinit var statePrefs: SharedPreferences

    private lateinit var statusText: TextView
    private lateinit var errorText: TextView
    private lateinit var enabledSwitch: Switch
    private lateinit var skipWantedSwitch: Switch
    private lateinit var minField: EditText
    private lateinit var maxField: EditText
    private lateinit var urlField: EditText
    private lateinit var intervalSpinner: Spinner
    private lateinit var notifButton: Button
    private lateinit var batteryButton: Button
    private lateinit var listHeader: TextView
    private lateinit var listContainer: LinearLayout
    private lateinit var emptyText: TextView

    private val hu = Locale.forLanguageTag("hu-HU")

    // Kept in a field: SharedPreferences holds listeners only weakly.
    private val stateListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> render() }

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { render() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val root = findViewById<View>(R.id.root)
        val basePad = root.paddingLeft
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            v.updatePadding(
                left = basePad + bars.left, top = basePad + bars.top,
                right = basePad + bars.right, bottom = basePad + bars.bottom,
            )
            insets
        }

        settings = Settings(this)
        state = AppState(this)
        statePrefs = getSharedPreferences(AppState.NAME, MODE_PRIVATE)
        Notifier.ensureChannel(this)

        statusText = findViewById(R.id.status)
        errorText = findViewById(R.id.error)
        enabledSwitch = findViewById(R.id.enabled)
        skipWantedSwitch = findViewById(R.id.skip_wanted)
        minField = findViewById(R.id.min_price)
        maxField = findViewById(R.id.max_price)
        urlField = findViewById(R.id.url)
        intervalSpinner = findViewById(R.id.interval)
        notifButton = findViewById(R.id.notif_permission)
        batteryButton = findViewById(R.id.battery)
        listHeader = findViewById(R.id.list_header)
        listContainer = findViewById(R.id.list)
        emptyText = findViewById(R.id.empty)

        minField.setText(settings.minPrice.toString())
        maxField.setText(settings.maxPrice.toString())
        urlField.setText(settings.url)

        setupInterval()

        enabledSwitch.isChecked = settings.enabled
        enabledSwitch.setOnCheckedChangeListener { _, checked ->
            settings.enabled = checked
            Scheduler.apply(this)
            render()
        }

        skipWantedSwitch.isChecked = settings.skipWanted
        skipWantedSwitch.setOnCheckedChangeListener { _, checked ->
            if (checked == settings.skipWanted) return@setOnCheckedChangeListener
            settings.skipWanted = checked
            restartWatching()
        }

        findViewById<Button>(R.id.save).setOnClickListener { save() }
        findViewById<Button>(R.id.check_now).setOnClickListener {
            Scheduler.checkNow(this)
            statusText.setText(R.string.status_started)
        }
        notifButton.setOnClickListener { requestNotifications() }
        batteryButton.setOnClickListener { requestBatteryExemption() }

        if (savedInstanceState == null) {
            // Idempotent; the first time it also runs the first check right away.
            Scheduler.apply(this)
            if (!Notifier.canNotify(this)) requestNotifications()
        }
    }

    override fun onResume() {
        super.onResume()
        statePrefs.registerOnSharedPreferenceChangeListener(stateListener)
        render()
    }

    override fun onPause() {
        statePrefs.unregisterOnSharedPreferenceChangeListener(stateListener)
        super.onPause()
    }

    private fun setupInterval() {
        val labels = resources.getStringArray(R.array.interval_labels)
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, labels)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        intervalSpinner.adapter = adapter
        intervalSpinner.setSelection(Settings.INTERVALS.indexOf(settings.intervalMinutes).coerceAtLeast(0))
        intervalSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val minutes = Settings.INTERVALS[position]
                if (minutes != settings.intervalMinutes) {
                    settings.intervalMinutes = minutes
                    Scheduler.apply(this@MainActivity)
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
    }

    private fun save() {
        val min = minField.text.toString().filter(Char::isDigit).toLongOrNull()
        val max = maxField.text.toString().filter(Char::isDigit).toLongOrNull()
        val url = urlField.text.toString().trim()
        when {
            min == null || max == null -> return toast(R.string.err_price_missing)
            min > max -> return toast(R.string.err_price_order)
            url.toHttpUrlOrNull() == null -> return toast(R.string.err_url)
        }
        val changed = min != settings.minPrice || max != settings.maxPrice || url != settings.url
        settings.minPrice = min!!
        settings.maxPrice = max!!
        settings.url = url
        minField.setText(min.toString())
        maxField.setText(max.toString())
        hideKeyboard()
        if (changed) restartWatching() else toast(R.string.saved)
        render()
    }

    /** New filter: record what is already there silently, then watch for new ones. */
    private fun restartWatching() {
        state.resetBaseline()
        Scheduler.checkNow(this)
        toast(R.string.saved_rebaseline)
    }

    private fun render() {
        val lastCheck = state.lastCheck
        statusText.text = when {
            state.checking -> getString(R.string.status_checking)
            lastCheck == 0L -> getString(R.string.status_never)
            else -> getString(
                R.string.status_last,
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, hu).format(Date(lastCheck)),
                state.lastTotal,
            )
        }
        val error = state.lastError
        errorText.isVisible = error != null
        errorText.text = error?.let { getString(R.string.error_prefix, it) }

        if (enabledSwitch.isChecked != settings.enabled) enabledSwitch.isChecked = settings.enabled
        notifButton.isVisible = !Notifier.canNotify(this)
        batteryButton.isVisible = !isIgnoringBatteryOptimizations()

        val matches = state.matches
        listHeader.text = getString(
            R.string.list_header, formatFt(settings.minPrice), formatFt(settings.maxPrice), matches.size,
        )
        emptyText.isVisible = matches.isEmpty() && lastCheck != 0L && error == null

        listContainer.removeAllViews()
        val inflater = LayoutInflater.from(this)
        val recent = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        for (stored in matches) {
            val ad = stored.ad
            val item = inflater.inflate(R.layout.item_ad, listContainer, false)
            item.findViewById<TextView>(R.id.price).text = ad.priceText
            item.findViewById<TextView>(R.id.title).text = ad.title
            item.findViewById<TextView>(R.id.meta).text =
                listOfNotNull(ad.city, ad.time, getString(R.string.iced).takeIf { ad.iced })
                    .filter { it.isNotBlank() }.joinToString(" · ")
            item.findViewById<View>(R.id.badge_new).isVisible = stored.firstSeen > recent
            if (ad.iced) item.alpha = 0.5f
            item.setOnClickListener { open(ad.url) }
            listContainer.addView(item)
        }
    }

    private fun formatFt(value: Long) = String.format(hu, "%,d Ft", value)

    private fun open(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: ActivityNotFoundException) {
            toast(R.string.err_no_browser)
        }
    }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun isIgnoringBatteryOptimizations(): Boolean =
        getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)

    @SuppressLint("BatteryLife") // Sideloaded personal tool: reliable background checks are the point.
    private fun requestBatteryExemption() {
        val direct = Intent(
            android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:$packageName"),
        )
        try {
            startActivity(direct)
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e2: ActivityNotFoundException) {
                toast(R.string.err_battery_settings)
            }
        }
    }

    private fun hideKeyboard() {
        currentFocus?.let {
            getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(it.windowToken, 0)
            it.clearFocus()
        }
    }

    private fun toast(res: Int) {
        Toast.makeText(this, res, Toast.LENGTH_SHORT).show()
    }
}
