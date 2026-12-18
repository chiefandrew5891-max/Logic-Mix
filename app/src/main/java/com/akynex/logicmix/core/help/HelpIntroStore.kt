package com.akynex.logicmix.core.help

import android.content.Context
import com.akynex.logicmix.domain.help.HelpIntroLedger
import com.akynex.logicmix.domain.help.HelpKv
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** First-run help state in its own SharedPreferences file: never mixed with progress, economy or hints. */
@Singleton
class HelpIntroStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("help_intro", Context.MODE_PRIVATE)

    val ledger = HelpIntroLedger(object : HelpKv {
        override fun get(key: String): String? = prefs.getString(key, null)
        override fun put(key: String, value: String) { prefs.edit().putString(key, value).apply() }
    })
}
