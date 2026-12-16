// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.ios.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import helium314.keyboard.latin.R
import helium314.keyboard.settings.ios.IosScreen
import helium314.keyboard.settings.ios.iosGroup

/** Plain-language privacy policy; the app has no internet permission. */
@Composable
fun IosPrivacyScreen(onBack: () -> Unit) {
    val title = stringResource(R.string.nova_privacy)
    val body = stringResource(R.string.nova_privacy_body)
    IosScreen(title, onBack) {
        iosGroup(
            header = title.uppercase(),
            footer = body,
            rows = emptyList(),
        )
    }
}
