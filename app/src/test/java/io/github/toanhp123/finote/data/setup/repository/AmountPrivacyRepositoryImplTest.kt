package io.github.toanhp123.finote.data.setup.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AmountPrivacyRepositoryImplTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val prefs = context.getSharedPreferences("amount_privacy", Context.MODE_PRIVATE)

    @Before
    fun setUp() {
        prefs.edit().clear().commit()
    }

    @Test
    fun `amounts show until the user hides them`() {
        assertFalse(AmountPrivacyRepositoryImpl(context).isHidden.value)
    }

    @Test
    fun `the first read is the stored choice`() {
        prefs.edit().putBoolean("is_hidden", true).commit()

        // No collector: a cold start reads .value before the first frame.
        assertTrue(AmountPrivacyRepositoryImpl(context).isHidden.value)
    }

    @Test
    fun `setting it changes the flow and the store`() {
        val repository = AmountPrivacyRepositoryImpl(context)

        repository.setHidden(true)

        assertTrue(repository.isHidden.value)
        assertTrue(prefs.getBoolean("is_hidden", false))

        repository.setHidden(false)

        assertFalse(repository.isHidden.value)
        assertFalse(prefs.getBoolean("is_hidden", true))
    }
}
