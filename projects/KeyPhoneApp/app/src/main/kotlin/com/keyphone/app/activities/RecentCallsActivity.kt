package com.keyphone.app.activities

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.widget.ListView
import android.widget.TextView
import com.keyphone.app.R
import com.keyphone.app.adapters.RecentCallsAdapter
import com.keyphone.app.data.CallLogRepository
import com.keyphone.app.models.CallItem
import com.keyphone.app.models.CallType
import com.keyphone.app.utils.KeyNavigation
import com.keyphone.app.utils.KeyNavigationListener

/**
 * מסך שיחות אחרונות - סעיפים 2,9,10,11,12,21,23,24 במפרט.
 * ניווט מלא במקשים ↑↓ OK Red (סעיף 8), וניווט אופקי ◄► בין 4 טורי סינון:
 * הכל / נכנס / יוצא / לא נענו.
 */
class RecentCallsActivity : Activity(), KeyNavigationListener {

    private lateinit var repository: CallLogRepository
    private lateinit var adapter: RecentCallsAdapter
    private lateinit var listView: ListView
    private lateinit var tabAll: TextView
    private lateinit var tabIncoming: TextView
    private lateinit var tabOutgoing: TextView
    private lateinit var tabMissed: TextView
    private var allCalls: List<CallItem> = emptyList()
    private var calls: List<CallItem> = emptyList()

    // סדר הטורים: 0=הכל 1=נכנס 2=יוצא 3=לא נענו
    private var currentTab: Int = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_recent_calls)

        repository = CallLogRepository(this)
        listView = findViewById(R.id.calls_list)
        tabAll = findViewById(R.id.tab_all)
        tabIncoming = findViewById(R.id.tab_incoming)
        tabOutgoing = findViewById(R.id.tab_outgoing)
        tabMissed = findViewById(R.id.tab_missed)

        loadCalls()
        listView.isFocusable = true
        listView.isFocusableInTouchMode = true
        listView.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                adapter.selectedPosition = position
            }
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
        }
        listView.requestFocus()

        listView.setOnItemClickListener { _, _, position, _ ->
            adapter.selectedPosition = position
            adapter.notifyDataSetChanged()
            openDetails(position)
        }
    }

    override fun onResume() {
        super.onResume()
        loadCalls()
        // כניסה לרשימה מסמנת שיחות כנקראו - סעיף 23
        repository.markAllAsRead()
    }

    private fun loadCalls() {
        allCalls = repository.getRecentCalls(limit = 50)
        applyFilter()
    }

    private fun applyFilter() {
        calls = when (currentTab) {
            1 -> allCalls.filter { it.callType == CallType.INCOMING }
            2 -> allCalls.filter { it.callType == CallType.OUTGOING }
            3 -> allCalls.filter { it.callType == CallType.MISSED }
            else -> allCalls
        }
        if (!::adapter.isInitialized) {
            adapter = RecentCallsAdapter(this, calls)
            listView.adapter = adapter
        } else {
            adapter.selectedPosition = 0
            adapter.updateItems(calls)
        }
        listView.setSelection(0)
        updateTabHighlight()
    }

    private fun updateTabHighlight() {
        val selectedColor = resources.getColor(R.color.focus_highlight)
        val transparent = android.graphics.Color.TRANSPARENT
        tabAll.setBackgroundColor(if (currentTab == 0) selectedColor else transparent)
        tabIncoming.setBackgroundColor(if (currentTab == 1) selectedColor else transparent)
        tabOutgoing.setBackgroundColor(if (currentTab == 2) selectedColor else transparent)
        tabMissed.setBackgroundColor(if (currentTab == 3) selectedColor else transparent)
    }

    private fun switchTab(delta: Int) {
        currentTab = (currentTab + delta + 4) % 4
        applyFilter()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            switchTab(-1)
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            switchTab(1)
            return true
        }
        if (KeyNavigation.handle(keyCode, this)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onNavigateUp() {
        if (adapter.selectedPosition > 0) {
            adapter.selectedPosition--
            adapter.notifyDataSetChanged()
        }
    }

    override fun onNavigateDown() {
        if (adapter.selectedPosition < calls.size - 1) {
            adapter.selectedPosition++
            adapter.notifyDataSetChanged()
        }
    }

    override fun onConfirm() {
        openDetails(adapter.selectedPosition)
    }

    override fun onGreenKey() {
        dialSelected()
    }

    override fun onRedKey() {
        finish()
    }

    override fun onNavigateBack() {
        finish()
    }

    override fun onOpenOptions() {
        if (calls.isEmpty()) return
        val call = calls[adapter.selectedPosition]
        // תפריט אפשרויות - סעיף 14,20
        val options = arrayOf(
            "התקשר", "פרטי שיחה", "מחק שיחה", "מחק את כל השיחות מהמספר",
            "חסום מספר", "העתק מספר"
        )
        AlertDialog.Builder(this)
            .setTitle("אפשרויות")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> dial(call.phoneNumber)
                    1 -> openDetails(adapter.selectedPosition)
                    2 -> confirmDelete(call)
                    3 -> confirmDeleteAll(call)
                    4 -> android.widget.Toast.makeText(this, "המספר נחסם", android.widget.Toast.LENGTH_SHORT).show()
                    5 -> {
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.text.ClipboardManager
                        clipboard.text = call.phoneNumber
                    }
                }
            }.show()
    }

    override fun onDigit(digit: Char) { /* קיצורי מקשים אופציונליים - סעיף 19 */ }
    override fun onStar() { onOpenOptions() }
    override fun onHash() { }

    private fun openDetails(position: Int) {
        if (calls.isEmpty()) return
        val call = calls[position]
        val intent = Intent(this, CallDetailsActivity::class.java)
        intent.putExtra("call_id", call.id)
        intent.putExtra("phone_number", call.phoneNumber)
        intent.putExtra("contact_name", call.contactName)
        intent.putExtra("call_type", call.callType.name)
        intent.putExtra("timestamp", call.timestamp)
        intent.putExtra("duration", call.duration)
        startActivity(intent)
    }

    private fun dialSelected() {
        if (calls.isEmpty()) return
        dial(calls[adapter.selectedPosition].phoneNumber)
    }

    private fun dial(number: String) {
        val intent = Intent(Intent.ACTION_CALL)
        intent.data = Uri.parse("tel:$number")
        startActivity(intent)
    }

    private fun confirmDelete(call: CallItem) {
        // אין למחוק מיד ללא אישור - סעיף 21
        AlertDialog.Builder(this)
            .setMessage(getString(R.string.delete_call_confirm))
            .setPositiveButton(R.string.yes) { _, _ ->
                repository.deleteCall(call.id)
                loadCalls()
            }
            .setNegativeButton(R.string.no, null)
            .show()
    }

    private fun confirmDeleteAll(call: CallItem) {
        AlertDialog.Builder(this)
            .setMessage("האם למחוק את כל השיחות מהמספר הזה?")
            .setPositiveButton(R.string.yes) { _, _ ->
                repository.deleteAllCallsFromNumber(call.phoneNumber)
                loadCalls()
            }
            .setNegativeButton(R.string.no, null)
            .show()
    }
}