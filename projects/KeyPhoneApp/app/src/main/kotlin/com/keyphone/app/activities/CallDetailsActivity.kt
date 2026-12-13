package com.keyphone.app.activities

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.TextView
import com.keyphone.app.R
import com.keyphone.app.data.CallLogRepository
import com.keyphone.app.models.CallType
import com.keyphone.app.utils.DateFormatter
import com.keyphone.app.utils.KeyNavigation
import com.keyphone.app.utils.KeyNavigationListener
import com.keyphone.app.utils.PhoneFormatter

/**
 * מסך פרטי שיחה - סעיף 13,14 במפרט
 */
class CallDetailsActivity : Activity(), KeyNavigationListener {

    private lateinit var repository: CallLogRepository
    private var callId: Long = -1
    private var phoneNumber: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_call_details)
        repository = CallLogRepository(this)

        callId = intent.getLongExtra("call_id", -1)
        phoneNumber = intent.getStringExtra("phone_number") ?: ""
        val contactName = intent.getStringExtra("contact_name")
        val callType = CallType.valueOf(intent.getStringExtra("call_type") ?: "INCOMING")
        val timestamp = intent.getLongExtra("timestamp", 0)
        val duration = intent.getLongExtra("duration", 0)

        findViewById<TextView>(R.id.detail_name).text =
            contactName ?: getString(R.string.unsaved_number)
        findViewById<TextView>(R.id.detail_number).text = PhoneFormatter.format(phoneNumber)
        findViewById<TextView>(R.id.detail_type).text = when (callType) {
            CallType.INCOMING -> "↑ " + getString(R.string.incoming_call)
            CallType.OUTGOING -> "↓ " + getString(R.string.outgoing_call)
            CallType.MISSED -> "● " + getString(R.string.missed_call)
        }
        findViewById<TextView>(R.id.detail_time).text = DateFormatter.formatCallTime(timestamp)
        findViewById<TextView>(R.id.detail_duration).text =
            "משך: " + DateFormatter.formatDuration(duration)

        findViewById<View>(R.id.action_call).setOnClickListener { dial() }
        findViewById<View>(R.id.action_delete).setOnClickListener { confirmDelete() }
        findViewById<View>(R.id.action_history).setOnClickListener {
            val i = Intent(this, RecentCallsActivity::class.java)
            startActivity(i)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (KeyNavigation.handle(keyCode, this)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onNavigateUp() {}
    override fun onNavigateDown() {}
    override fun onConfirm() { dial() }
    override fun onGreenKey() { dial() }
    override fun onRedKey() { finish() }
    override fun onNavigateBack() { finish() }
    override fun onOpenOptions() {}
    override fun onDigit(digit: Char) {}
    override fun onStar() {}
    override fun onHash() {}

    private fun dial() {
        val intent = Intent(Intent.ACTION_CALL)
        intent.data = Uri.parse("tel:$phoneNumber")
        startActivity(intent)
    }

    private fun confirmDelete() {
        AlertDialog.Builder(this)
            .setMessage(getString(R.string.delete_call_confirm))
            .setPositiveButton(R.string.yes) { _, _ ->
                repository.deleteCall(callId)
                finish()
            }
            .setNegativeButton(R.string.no, null)
            .show()
    }
}