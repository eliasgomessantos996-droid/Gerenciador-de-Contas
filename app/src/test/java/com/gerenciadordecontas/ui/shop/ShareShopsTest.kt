package com.gerenciadordecontas.ui.shop

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gerenciadordecontas.TestApp
import com.gerenciadordecontas.domain.Fruit
import com.gerenciadordecontas.domain.FruitCatalog
import com.gerenciadordecontas.domain.Shop
import com.gerenciadordecontas.domain.Stock
import com.gerenciadordecontas.widget.photograph
import java.time.Instant
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** What the other apps of the phone get. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "pt-rBR-w360dp-h780dp-xhdpi")
class ShareShopsTest {

    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<TestApp>()
    private val zone = TimeZone.getDefault()

    private fun fruits(vararg ids: String): List<Fruit> = ids.map { FruitCatalog.find(it)!! }

    private val change = Instant.parse("2026-12-28T16:00:00Z").toEpochMilli()
    private val onSale = mapOf(
        Shop.NORMAL to Stock(change, fruits("kitsune", "light", "spike")),
        Shop.MIRAGE to Stock(change, fruits("dragon_east", "ghost", "magma", "dark", "flame", "spike"), unknown = listOf("Nova")),
    )

    @Before
    fun inBrazil() = TimeZone.setDefault(TimeZone.getTimeZone("America/Sao_Paulo"))

    @After
    fun backHome() = TimeZone.setDefault(zone)

    @Test
    fun `in words`() {
        assertEquals(
            "Loja normal (até 17:00): Kitsune, Light e Spike\n" +
                "Ilha da Miragem (até 15:00): Dragon (East), Ghost, Magma, Dark, Flame, Spike e Nova",
            app.inWords(onSale),
        )
    }

    @Test
    fun `the user chooses the app, which gets a picture and the words`() {
        val screen = Robolectric.buildActivity(ComponentActivity::class.java).get()
        runBlocking { screen.shareShops(onSale) }
        val chooser = shadowOf(screen).nextStartedActivity
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val sent = IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals("image/png", sent.type)
        assertEquals(app.inWords(onSale), sent.getStringExtra(Intent.EXTRA_TEXT))
        val picture = IntentCompat.getParcelableExtra(sent, Intent.EXTRA_STREAM, Uri::class.java)!!
        val image = app.contentResolver.openInputStream(picture).use(BitmapFactory::decodeStream)
        assertEquals("wide enough to look good in a chat", 1080, image.width)
        assertEquals(Intent.FLAG_GRANT_READ_URI_PERMISSION, sent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    @Test
    fun `there is nothing to send while nobody knows what is on sale`() {
        runBlocking { app.shareShops(emptyMap()) }
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test
    fun `what the picture looks like`() {
        val picture = ShopPicture(app).draw(onSale).asImageBitmap()
        compose.photograph("168-compartilhar-loja") { Image(picture, null, Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) }
    }
}
