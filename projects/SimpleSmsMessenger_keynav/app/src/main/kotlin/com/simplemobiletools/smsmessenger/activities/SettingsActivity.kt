package com.simplemobiletools.smsmessenger.activities

import android.os.Bundle
import android.view.KeyEvent
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import com.simplemobiletools.smsmessenger.databinding.ActivitySettingsBinding
import com.simplemobiletools.smsmessenger.helpers.Config
import com.simplemobiletools.smsmessenger.helpers.KeyboardNavigationHelper

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var config: Config

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = getString(com.simplemobiletools.smsmessenger.R.string.settings)

        config = Config.newInstance(this)
        setupSettings()
        setupKeyboardNavigation()
    }

    private fun setupSettings() {
        binding.settingsShowCharacterCounter.isChecked = config.showCharacterCounter
        binding.settingsSendOnEnter.isChecked = config.sendOnEnter

        binding.settingsShowCharacterCounterHolder.setOnClickListener {
            binding.settingsShowCharacterCounter.toggle()
            config.showCharacterCounter = binding.settingsShowCharacterCounter.isChecked
        }
        binding.settingsSendOnEnterHolder.setOnClickListener {
            binding.settingsSendOnEnter.toggle()
            config.sendOnEnter = binding.settingsSendOnEnter.isChecked
        }
    }

    private fun setupKeyboardNavigation() {
        // Make settings rows focusable for D-pad navigation
        KeyboardNavigationHelper.chainFocusViews(
            binding.settingsShowCharacterCounterHolder,
            binding.settingsSendOnEnterHolder
        )

        // Space/Enter toggles focused setting
        binding.settingsShowCharacterCounterHolder.setOnKeyListener { v, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN &&
                (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                v.performClick(); true
            } else false
        }
        binding.settingsSendOnEnterHolder.setOnKeyListener { v, keyCode, event ->
            if (event.action == KeyEvent.ACTION_DOWN &&
                (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_DPAD_CENTER)) {
                v.performClick(); true
            } else false
        }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> { onBackPressed(); true }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
