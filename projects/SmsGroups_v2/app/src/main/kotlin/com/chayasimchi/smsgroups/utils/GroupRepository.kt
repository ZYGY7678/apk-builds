package com.chayasimchi.smsgroups.utils

import android.content.Context
import android.content.SharedPreferences
import com.chayasimchi.smsgroups.models.Contact
import com.chayasimchi.smsgroups.models.Group
import com.chayasimchi.smsgroups.models.Message
import org.json.JSONArray
import org.json.JSONObject

class GroupRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("groups_data", Context.MODE_PRIVATE)

    fun saveGroup(group: Group) {
        val groups = getGroups().toMutableList()
        val existing = groups.indexOfFirst { it.id == group.id }
        if (existing >= 0) groups[existing] = group else groups.add(group)
        val arr = JSONArray()
        groups.forEach { arr.put(groupToJson(it)) }
        prefs.edit().putString("groups", arr.toString()).apply()
    }

    fun getGroups(): List<Group> {
        val json = prefs.getString("groups", "[]") ?: "[]"
        val arr = JSONArray(json)
        return (0 until arr.length()).map { jsonToGroup(arr.getJSONObject(it)) }
    }

    fun deleteGroup(groupId: Long) {
        val groups = getGroups().filter { it.id != groupId }
        val arr = JSONArray()
        groups.forEach { arr.put(groupToJson(it)) }
        prefs.edit().putString("groups", arr.toString()).apply()
        prefs.edit().remove("messages_$groupId").apply()
    }

    fun getNextGroupId(): Long {
        val id = prefs.getLong("next_group_id", 1L)
        prefs.edit().putLong("next_group_id", id + 1).apply()
        return id
    }

    fun getGroupBySymbol(symbol: String): Group? = getGroups().firstOrNull { it.symbol == symbol }

    fun saveMessage(message: Message) {
        val messages = getMessages(message.groupId).toMutableList()
        messages.add(message)
        val arr = JSONArray()
        messages.forEach { arr.put(messageToJson(it)) }
        prefs.edit().putString("messages_${message.groupId}", arr.toString()).apply()
    }

    fun getMessages(groupId: Long): List<Message> {
        val json = prefs.getString("messages_$groupId", "[]") ?: "[]"
        val arr = JSONArray(json)
        return (0 until arr.length()).map { jsonToMessage(arr.getJSONObject(it)) }
    }

    fun saveContactImage(phone: String, imagePath: String) {
        prefs.edit().putString("contact_img_$phone", imagePath).apply()
    }

    fun getContactImage(phone: String): String? = prefs.getString("contact_img_$phone", null)

    private fun groupToJson(g: Group): JSONObject {
        val obj = JSONObject()
        obj.put("id", g.id)
        obj.put("name", g.name)
        obj.put("symbol", g.symbol)
        obj.put("imagePath", g.imagePath ?: "")
        obj.put("createdAt", g.createdAt)
        val members = JSONArray()
        g.members.forEach {
            val m = JSONObject()
            m.put("id", it.id)
            m.put("name", it.name)
            m.put("phone", it.phoneNumber)
            m.put("imagePath", it.imagePath ?: "")
            members.put(m)
        }
        obj.put("members", members)
        return obj
    }

    private fun jsonToGroup(obj: JSONObject): Group {
        val members = mutableListOf<Contact>()
        val arr = obj.getJSONArray("members")
        for (i in 0 until arr.length()) {
            val m = arr.getJSONObject(i)
            members.add(Contact(m.getLong("id"), m.getString("name"), m.getString("phone"),
                m.getString("imagePath").takeIf { it.isNotEmpty() }))
        }
        return Group(obj.getLong("id"), obj.getString("name"), obj.getString("symbol"),
            members, obj.getString("imagePath").takeIf { it.isNotEmpty() }, obj.getLong("createdAt"))
    }

    private fun messageToJson(m: Message): JSONObject {
        val obj = JSONObject()
        obj.put("id", m.id)
        obj.put("groupId", m.groupId)
        obj.put("senderName", m.senderName)
        obj.put("content", m.content)
        obj.put("timestamp", m.timestamp)
        obj.put("isOutgoing", m.isOutgoing)
        obj.put("senderPhone", m.senderPhone)
        return obj
    }

    private fun jsonToMessage(obj: JSONObject): Message {
        return Message(obj.getLong("id"), obj.getLong("groupId"), obj.getString("senderName"),
            obj.getString("content"), obj.getLong("timestamp"), obj.getBoolean("isOutgoing"),
            obj.optString("senderPhone", ""))
    }

    companion object {
        @Volatile private var instance: GroupRepository? = null
        fun getInstance(context: Context): GroupRepository {
            return instance ?: synchronized(this) {
                instance ?: GroupRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}