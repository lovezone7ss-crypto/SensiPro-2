package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ProfileStore
import com.example.engine.PlayStyle
import com.example.engine.Scope
import com.example.engine.SensiSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("SensiPro", appName)
    }

    @Test
    fun `profile store persists style, offsets, and custom profiles`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ProfileStore(context)
        store.setStyle(PlayStyle.DRAG)
        assertEquals(PlayStyle.DRAG, store.style())

        store.setOffset(PlayStyle.DRAG, Scope.GENERAL, 4)
        assertEquals(4, store.offsets(PlayStyle.DRAG)[Scope.GENERAL])

        val custom = SensiSet(Scope.values().associateWith { 85 })
        val saved = store.saveProfile("ProHeadshot", custom)
        assertNotNull(saved)
        assertEquals(85, store.profiles()[saved]?.get(Scope.RED_DOT))
    }
}
