/*
 * UrbanChat extras.
 */

package io.element.android.features.messages.impl

import android.content.Context
import io.element.android.libraries.urbanextras.UrbanExtras
import io.mockk.every
import io.mockk.mockk
import org.junit.rules.ExternalResource
import java.nio.file.Files

/** The app calls [UrbanExtras.init] when it starts. Unit tests have no app, so presenters need it done here. */
class UrbanExtrasRule : ExternalResource() {
    override fun before() {
        val context = mockk<Context>(relaxed = true)
        every { context.applicationContext } returns context
        every { context.filesDir } returns filesDir
        UrbanExtras.init(context)
    }

    private companion object {
        // One folder for the whole test run: the extras stores are singletons and keep the first one they see.
        val filesDir = Files.createTempDirectory("urbanextras").toFile()
    }
}
