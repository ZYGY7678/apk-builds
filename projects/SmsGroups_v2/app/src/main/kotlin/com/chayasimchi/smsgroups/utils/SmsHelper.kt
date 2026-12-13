package com.chayasimchi.smsgroups.utils

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import android.telephony.SmsManager
import com.chayasimchi.smsgroups.models.GroupMember

object SmsHelper {

    fun sendGroupMessage(context: Context, members: List<GroupMember>, symbol: String, message: String) {
        val myName = Prefs.myName
        val fullMessage = "$symbol\"$myName\"\n\n$message"
        val smsManager = SmsManager.getDefault()
        for (member in members) {
            val parts = smsManager.divideMessage(fullMessage)
            smsManager.sendMultipartTextMessage(member.phoneNumber, null, parts, null, null)
        }
        playSound(context, Prefs.sendSoundUri)
    }

    fun parseIncomingMessage(body: String, knownSymbols: List<String>): Triple<String, String, String>? {
        // Returns Triple(symbol, senderName, content) or null if not a group message
        for (symbol in knownSymbols) {
            if (body.startsWith(symbol)) {
                val rest = body.substring(symbol.length)
                // Find closing quote
                val closeQuote = rest.indexOf('"')
                if (closeQuote > 0) {
                    val senderName = rest.substring(1, closeQuote) // skip opening "
                    val afterName = rest.substring(closeQuote + 1)
                    val content = afterName.trimStart('\n', '\r')
                    return Triple(symbol, "\"$senderName\"", content)
                }
            }
        }
        return null
    }

    fun playSound(context: Context, uriString: String) {
        try {
            if (uriString.isEmpty()) return
            val mp = MediaPlayer()
            mp.setDataSource(context, Uri.parse(uriString))
            mp.prepare()
            mp.start()
            mp.setOnCompletionListener { it.release() }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
