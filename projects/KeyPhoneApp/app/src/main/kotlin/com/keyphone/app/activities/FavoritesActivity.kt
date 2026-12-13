package com.keyphone.app.activities

import com.keyphone.app.R

/**
 * מסך מועדפים - סעיף 25 במפרט.
 * יורש מ-ContactsActivity ומסנן רק אנשי קשר מסומנים כמועדפים.
 */
class FavoritesActivity : ContactsActivity() {

    override fun loadContacts() {
        contacts = repository.getFavorites()
        bindAdapter()
        findViewById<android.widget.TextView>(R.id.contacts_title)?.setText(R.string.title_favorites)
    }
}