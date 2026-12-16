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
    IosScreen(stringResource(R.string.nova_privacy), onBack) {
        iosGroup(
            header = stringResource(R.string.nova_privacy).uppercase(),
            footer = stringResource(R.string.nova_privacy_body),
            rows = emptyList(),
        )
    }
}
