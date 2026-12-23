package de.mdm3d.mausturbo

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

class MainActivity : Activity() {

    companion object {
        const val PRIVACY_URL = "https://github.com/ichmml/maus-turbo/blob/main/DATENSCHUTZ.md"
    }

    private lateinit var status: TextView
    private lateinit var onOff: Switch
    private lateinit var speedLabel: TextView
    private lateinit var speedBar: SeekBar
    private lateinit var sizeLabel: TextView
    private lateinit var diag: TextView
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())
    private var hoverInfo = "noch keine (Zeiger über diese App bewegen)"
    private val refresh = object : Runnable {
        override fun run() {
            diag.text = Diag.text(this@MainActivity) +
                "Zeiger über dieser App kommt von: " + hoverInfo
            ui.postDelayed(this, 1000)
        }
    }

    private val dp get() = resources.displayMetrics.density

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        title = getString(R.string.app_name)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((24 * dp).toInt(), (24 * dp).toInt(), (24 * dp).toInt(), (24 * dp).toInt())
        }

        root.addView(text(28f).apply {
            text = getString(R.string.app_name)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        })

        status = text(17f)
        root.addView(status)

        root.addView(button("Bedienungshilfe öffnen") {
            if (Prefs.consent(this)) openAccessibility() else askConsent(true)
        })
        root.addView(button("App-Info öffnen (eingeschränkte Einstellungen)") {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        })

        root.addView(gap())

        onOff = Switch(this).apply {
            text = "Turbo-Maus an"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            minHeight = (72 * dp).toInt()
            isChecked = Prefs.enabled(this@MainActivity)
            setOnCheckedChangeListener { _, checked -> Prefs.setEnabled(this@MainActivity, checked) }
        }
        root.addView(onOff, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        root.addView(toggle("Schwebender Knopf über allen Apps", Prefs.floatButton(this)) {
            Prefs.setFloatButton(this, it)
        })
        root.addView(toggle("Randschutz oben und unten (zum Durchkommen länger gegen den Rand drücken)", Prefs.edgeGuard(this)) {
            Prefs.setEdgeGuard(this, it)
        })

        root.addView(gap())

        speedLabel = text(20f)
        root.addView(speedLabel)
        // 1,0x bis 8,0x in Zehntelschritten
        val steps = ((Prefs.SPEED_MAX - Prefs.SPEED_MIN) * 10).toInt()
        speedBar = bar(steps, ((Prefs.speed(this) - Prefs.SPEED_MIN) * 10).toInt()) { p ->
            val v = Prefs.SPEED_MIN + p / 10f
            Prefs.setSpeed(this, v)
            showSpeed(v)
        }
        root.addView(speedBar)
        val minus = button("− 0,5") { nudge(-0.5f) }
        val plus = button("+ 0,5") { nudge(0.5f) }
        root.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(minus, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(plus, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        })
        showSpeed(Prefs.speed(this))

        root.addView(gap())

        sizeLabel = text(18f)
        root.addView(sizeLabel)
        root.addView(bar(20, ((Prefs.size(this) - 1f) * 10).toInt()) { p ->
            val v = 1f + p / 10f
            Prefs.setSize(this, v)
            showSize(v)
        })
        showSize(Prefs.size(this))

        root.addView(gap())
        root.addView(text(15f).apply {
            text = "So geht's: Stell zuerst in den Android-Einstellungen die Zeigergeschwindigkeit auf " +
                "das Maximum. Maus-Turbo multipliziert dann jede Bewegung mit dem Faktor oben.\n\n" +
                "Linksklick = Tippen, gedrückt halten oder ziehen = Halten bzw. Wischen, " +
                "Rechtsklick = Zurück, Mittelklick = Startbildschirm, Mausrad = Scrollen.\n\n" +
                "Tipp: In den Schnelleinstellungen gibt es eine Maus-Turbo-Kachel zum schnellen An- und Ausschalten."
        })

        root.addView(gap())
        diag = text(14f).apply {
            setTextIsSelectable(true)
            visibility = android.view.View.GONE
        }
        root.addView(button("Diagnose anzeigen oder ausblenden") {
            diag.visibility =
                if (diag.visibility == android.view.View.GONE) android.view.View.VISIBLE
                else android.view.View.GONE
        })
        root.addView(diag)
        root.addView(button("Datenschutzerklärung") {
            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) }
        })

        val scroll = ScrollView(this).apply {
            addView(root)
            clipToPadding = false
            // Ab Android 15 malt die App bis unter die Systemleisten, deshalb selbst Abstand halten
            setOnApplyWindowInsetsListener { v, insets ->
                val i = insets.getInsets(
                    android.view.WindowInsets.Type.systemBars() or
                        android.view.WindowInsets.Type.displayCutout()
                )
                v.setPadding(i.left, i.top, i.right, i.bottom)
                android.view.WindowInsets.CONSUMED
            }
        }
        setContentView(scroll)

        val night = resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        val light = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (night) 0 else light, light)

        if (!Prefs.consent(this)) askConsent(false)
    }

    private fun openAccessibility() {
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    /** Hinweis, wofür die Bedienungshilfe gebraucht wird, mit ausdrücklicher Zustimmung */
    private fun askConsent(thenOpen: Boolean) {
        android.app.AlertDialog.Builder(this)
            .setTitle("Wofür Maus-Turbo die Bedienungshilfe braucht")
            .setMessage(R.string.disclosure)
            .setPositiveButton("Einverstanden") { _, _ ->
                Prefs.setConsent(this)
                if (thenOpen) openAccessibility()
            }
            .setNegativeButton("Nicht jetzt", null)
            .show()
    }

    override fun dispatchGenericMotionEvent(e: android.view.MotionEvent): Boolean {
        val dev = android.view.InputDevice.getDevice(e.deviceId)
        hoverInfo = "\"%s\" (Geräte-ID %d), Quelle 0x%X, Werkzeug %d".format(
            dev?.name ?: "unbekannt", e.deviceId, e.source, e.getToolType(0)
        )
        return super.dispatchGenericMotionEvent(e)
    }

    override fun onPause() {
        super.onPause()
        ui.removeCallbacks(refresh)
    }

    override fun onResume() {
        super.onResume()
        ui.post(refresh)
        onOff.isChecked = Prefs.enabled(this)
        status.text = if (serviceEnabled()) {
            "✅ Bedienungshilfe ist aktiv."
        } else {
            "⚠️ Bedienungshilfe ist noch aus. Tippe auf \"Bedienungshilfe öffnen\" und schalte " +
                "Maus-Turbo unter \"Installierte Apps\" ein. Ist der Schalter gesperrt: App-Info öffnen, " +
                "oben rechts ⋮ und \"Eingeschränkte Einstellungen zulassen\"."
        }
    }

    private fun nudge(delta: Float) {
        val v = (Prefs.speed(this) + delta).coerceIn(Prefs.SPEED_MIN, Prefs.SPEED_MAX)
        Prefs.setSpeed(this, v)
        speedBar.progress = ((v - Prefs.SPEED_MIN) * 10).toInt()
        showSpeed(v)
    }

    private fun showSpeed(v: Float) {
        speedLabel.text = "Geschwindigkeit: %.1f-fach".format(v)
    }

    private fun showSize(v: Float) {
        sizeLabel.text = "Zeigergröße: %.1f".format(v)
    }

    private fun serviceEnabled(): Boolean {
        val wanted = ComponentName(this, TurboMausService::class.java)
        val list = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(list)
        for (s in splitter) {
            if (ComponentName.unflattenFromString(s) == wanted) return true
        }
        return false
    }

    // ---------------------------------------------------------------- kleine Helfer

    private fun text(sp: Float) = TextView(this).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        setPadding(0, (8 * dp).toInt(), 0, (8 * dp).toInt())
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        minHeight = (64 * dp).toInt()
        gravity = Gravity.CENTER
        setOnClickListener { onClick() }
    }

    private fun toggle(label: String, value: Boolean, onChange: (Boolean) -> Unit) = Switch(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        minHeight = (64 * dp).toInt()
        isChecked = value
        setOnCheckedChangeListener { _, c -> onChange(c) }
        layoutParams = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
    }

    private fun bar(max: Int, value: Int, onChange: (Int) -> Unit) = SeekBar(this).apply {
        this.max = max
        progress = value.coerceIn(0, max)
        minimumHeight = (56 * dp).toInt()
        setPadding((16 * dp).toInt(), (20 * dp).toInt(), (16 * dp).toInt(), (20 * dp).toInt())
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                if (fromUser) onChange(p)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {}
        })
    }

    private fun gap() = TextView(this).apply { height = (16 * dp).toInt() }
}
