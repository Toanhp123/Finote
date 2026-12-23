package io.github.toanhp123.finote.data.account.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BalanceCutoffRepositoryImplTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `nothing stored is null`() =
        runTest {
            assertNull(BalanceCutoffRepositoryImpl(context).getCutoff())
        }

    @Test
    fun `set then get returns the value in a new instance`() =
        runTest {
            BalanceCutoffRepositoryImpl(context).setCutoff(1_700_000_000_000L)

            assertEquals(1_700_000_000_000L, BalanceCutoffRepositoryImpl(context).getCutoff())
        }
}
