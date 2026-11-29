package kg.fs.veylo.rss.ui.screens.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RssFeed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kg.fs.veylo.rss.R
import kg.fs.veylo.rss.ui.components.common.VeyloLogo
import kg.fs.veylo.rss.ui.theme.GlassSurface
import kg.fs.veylo.rss.ui.theme.SeusTopProgressBar
import kg.fs.veylo.rss.ui.theme.seusPopInEntrance

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    isAuthInProgress: Boolean,
    authErrorMessage: String?,
    onContinueWithSeus: () -> Unit,
    onContinueAsGuest: () -> Unit,
    onOpenAppLinkSettings: () -> Unit,
    onPasteCallbackUrl: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenConditions: () -> Unit = {},
    usesEnglishLegalFallback: Boolean = false,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        SeusTopProgressBar(
            visible = isAuthInProgress,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier.seusPopInEntrance(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VeyloLogo(size = 72.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = scheme.onBackground
                )
                Text(
                    text = stringResource(R.string.developer_name),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.onboarding_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(24.dp))

            GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .seusPopInEntrance(),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    OnboardingBullet(
                        icon = Icons.Rounded.Public,
                        text = stringResource(R.string.onboarding_bullet_public)
                    )
                    HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                    OnboardingBullet(
                        icon = Icons.Rounded.RssFeed,
                        text = stringResource(R.string.onboarding_bullet_local)
                    )
                    HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                    OnboardingBullet(
                        icon = Icons.Rounded.Visibility,
                        text = stringResource(R.string.onboarding_bullet_readonly)
                    )
                    HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant)
                    OnboardingBullet(
                        icon = Icons.Rounded.Lock,
                        text = stringResource(R.string.onboarding_bullet_optional)
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!authErrorMessage.isNullOrBlank()) {
                    Text(
                        text = authErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error,
                        textAlign = TextAlign.Center
                    )
                }

                if (isAuthInProgress) {
                    GlassSurface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(R.string.onboarding_auth_helper),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenAppLinkSettings,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, scheme.outlineVariant),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.auth_open_applink_settings),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = scheme.onSurface
                                    )
                                }
                                OutlinedButton(
                                    onClick = onPasteCallbackUrl,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, scheme.outlineVariant),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = stringResource(R.string.auth_paste_callback_cta),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = scheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onContinueWithSeus,
                    enabled = !isAuthInProgress,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    if (isAuthInProgress) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = scheme.onPrimary
                        )
                        Spacer(Modifier.size(10.dp))
                        Text(stringResource(R.string.onboarding_auth_in_progress))
                    } else {
                        Icon(
                            Icons.AutoMirrored.Rounded.Login,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.size(8.dp))
                        Text(stringResource(R.string.onboarding_continue_seus))
                    }
                }

                OutlinedButton(
                    onClick = onContinueAsGuest,
                    enabled = !isAuthInProgress,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, scheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(
                        Icons.Rounded.PersonOutline,
                        contentDescription = null,
                        tint = scheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.onboarding_continue_guest),
                        color = scheme.onSurface
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(onClick = onOpenPrivacy) {
                        Text(
                            text = stringResource(R.string.onboarding_privacy),
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    TextButton(onClick = onOpenTerms) {
                        Text(
                            text = stringResource(R.string.onboarding_terms),
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    TextButton(onClick = onOpenConditions) {
                        Text(
                            text = stringResource(R.string.onboarding_conditions),
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                if (usesEnglishLegalFallback) {
                    Text(
                        text = stringResource(R.string.legal_english_fallback_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardingBullet(
    icon: ImageVector,
    text: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurface
        )
    }
}
