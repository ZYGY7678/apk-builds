package com.chayasimchi.smsgroups.activities

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import com.chayasimchi.smsgroups.R
import com.chayasimchi.smsgroups.utils.AppPreferences

class SettingsActivity : AppCompatActivity() {
    private lateinit var prefs: AppPreferences
    private val PICK_SEND_SOUND = 200
    private val PICK_RECEIVE_SOUND = 201

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        setSupportActionBar(findViewById(R.id.toolbar))
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "הגדרות"

        prefs = AppPreferences.getInstance(this)

        val etName = findViewById<EditText>(R.id.et_my_name)
        val switchDark = findViewById<SwitchCompat>(R.id.switch_dark_mode)
        val spFont = findViewById<Spinner>(R.id.sp_font_family)
        val sbFontSize = findViewById<SeekBar>(R.id.sb_font_size)
        val tvFontSize = findViewById<TextView>(R.id.tv_font_size)
        val btnTextColor = findViewById<Button>(R.id.btn_text_color)
        val btnBgColor = findViewById<Button>(R.id.btn_bg_color)
        val btnSendSound = findViewById<Button>(R.id.btn_send_sound)
        val btnReceiveSound = findViewById<Button>(R.id.btn_receive_sound)
        val btnSave = findViewById<Button>(R.id.btn_save)

        etName.setText(prefs.myName)
        switchDark.isChecked = prefs.isDarkMode

        val fonts = arrayOf("ברירת מחדל", "Serif", "Monospace", "Sans-serif")
        spFont.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, fonts)
        val fontIdx = fonts.indexOfFirst { it.lowercase().contains(prefs.fontFamily) }.takeIf { it >= 0 } ?: 0
        spFont.setSelection(fontIdx)

        sbFontSize.max = 24
        sbFontSize.progress = prefs.fontSize - 10
        tvFontSize.text = "${prefs.fontSize}sp"
        sbFontSize.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar, progress: Int, fromUser: Boolean) {
                tvFontSize.text = "${progress + 10}sp"
            }
            override fun onStartTrackingTouch(sb: SeekBar) {}
            override fun onStopTrackingTouch(sb: SeekBar) {}
        })

        btnTextColor.setOnClickListener { showColorPicker(true) }
        btnBgColor.setOnClickListener { showColorPicker(false) }
        btnSendSound.setOnClickListener { pickSound(PICK_SEND_SOUND) }
        btnReceiveSound.setOnClickListener { pickSound(PICK_RECEIVE_SOUND) }

        btnSave.setOnClickListener {
            prefs.myName = etName.text.toString().trim()
            prefs.isDarkMode = switchDark.isChecked
            prefs.fontFamily = when (spFont.selectedItemPosition) {
                1 -> "serif"
                2 -> "monospace"
                3 -> "sans-serif"
                else -> "default"
            }
            prefs.fontSize = sbFontSize.progress + 10
            Toast.makeText(this, "ההגדרות נשמרו", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun showColorPicker(isText: Boolean) {
        val colors = arrayOf("שחור", "לבן", "כחול", "אדום", "ירוק", "כתום")
        val colorValues = intArrayOf(Color.BLACK, Color.WHITE, Color.BLUE, Color.RED, Color.GREEN, Color.parseColor("#FF8C00"))
        android.app.AlertDialog.Builder(this)
            .setTitle(if (isText) "צבע טקסט" else "צבע רקע")
            .setItems(colors) { _, which ->
                if (isText) prefs.textColor = colorValues[which]
                else prefs.backgroundColor = colorValues[which]
            }.show()
    }

    private fun pickSound(requestCode: Int) {
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
        intent.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        startActivityForResult(intent, requestCode)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == Activity.RESULT_OK) {
            val uri: Uri? = data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            when (requestCode) {
                PICK_SEND_SOUND -> prefs.sendSoundUri = uri?.toString() ?: "default_send"
                PICK_RECEIVE_SOUND -> prefs.receiveSoundUri = uri?.toString() ?: "default_receive"
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}