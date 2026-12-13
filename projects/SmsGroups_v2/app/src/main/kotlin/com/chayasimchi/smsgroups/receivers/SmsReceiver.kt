package com.chayasimchi.smsgroups.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.chayasimchi.smsgroups.database.AppDatabase
import com.chayasimchi.smsgroups.models.Message
import com.chayasimchi.smsgroups.utils.Prefs
import com.chayasimchi.smsgroups.utils.SmsHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        Prefs.init(context)
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        val body = messages.joinToString("") { it.messageBody }
        val sender = messages.firstOrNull()?.originatingAddress ?: return

        CoroutineScope(Dispatchers.IO).launch {
            val db = AppDatabase.getDatabase(context)
            val groups = db.groupDao().getAllGroups().first()
            val knownSymbols = groups.map { it.symbol }
            val parsed = SmsHelper.parseIncomingMessage(body, knownSymbols) ?: return@launch

            val (symbol, senderName, content) = parsed
            val group = groups.find { it.symbol == symbol } ?: return@launch

            // Verify sender is a member
            val members = db.groupMemberDao().getMembersOfGroup(group.id)
            val normalizedSender = sender.filter { it.isDigit() }
            val isMember = members.any { it.phoneNumber.filter { c -> c.isDigit() }.endsWith(normalizedSender) || normalizedSender.endsWith(it.phoneNumber.filter { c -> c.isDigit() }) }
            if (!isMember) return@launch

            db.messageDao().insertMessage(
                Message(
                    groupId = group.id,
                    senderName = senderName,
                    content = content,
                    isOutgoing = false
                )
            )
            SmsHelper.playSound(context, Prefs.receiveSoundUri)
        }
    }
}
