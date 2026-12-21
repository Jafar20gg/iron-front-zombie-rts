package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.AppLanguage
import com.example.game.data.FirebaseSafety
import com.example.game.data.GameStrings
import com.example.ui.components.GoogleSignInButton
import com.example.ui.components.attemptAutoSignIn
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.EnemyCrimson
import com.example.ui.theme.FriendlyEmerald
import com.example.ui.theme.SlateOliveBorder
import com.example.ui.theme.SlateOliveBorderStrong
import com.example.ui.theme.SlateOliveElevated
import com.example.ui.theme.SlateOliveSurfaceGlass
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AuthScreen(
    lang: AppLanguage,
    isOnline: Boolean = true,
    onToggleLanguage: () -> Unit,
    onAuthSuccess: () -> Unit,
    onContinueOffline: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val firebaseAvailable = remember(context) { FirebaseSafety.isAvailable(context) }
    val credentialManager = remember(context) { FirebaseSafety.safeCredentialManager(context) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(firebaseAvailable) {
        if (firebaseAvailable) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xA80F1510), Color(0x78101612), Color(0xCC0D120E))
                )
            )
            .safeDrawingPadding()
            .padding(16.dp)
    ) {
        Surface(
            color = SlateOliveSurfaceGlass,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, SlateOliveBorder),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .testTag("auth_lang_toggle")
                .clickable(onClick = onToggleLanguage)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = "Language",
                    tint = TacticalAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (lang == AppLanguage.AR) "EN" else "عربي",
                    color = TextPrimary,
                    fontFamily = ChakraPetchFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 430.dp)
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(16.dp))
                .background(SlateOliveSurfaceGlass)
                .border(1.5.dp, SlateOliveBorderStrong, RoundedCornerShape(16.dp))
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(TacticalAmber.copy(alpha = 0.2f))
                    .border(1.5.dp, TacticalAmber, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = TacticalAmber,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = GameStrings.appTitle(lang),
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDone,
                    contentDescription = null,
                    tint = FriendlyEmerald,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = GameStrings.authHeadline(lang),
                    style = MaterialTheme.typography.labelMedium,
                    color = TacticalAmber
                )
            }
            Text(
                text = GameStrings.authDescription(lang),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            if (!isOnline) {
                Surface(
                    color = TacticalAmber.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth().testTag("auth_offline_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = GameStrings.offlineBadge(lang),
                            tint = TacticalAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            text = GameStrings.offlineAuthHint(lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = TacticalAmber,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (errorMessage != null) {
                Surface(
                    color = EnemyCrimson.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, EnemyCrimson.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(2.dp))
            if (firebaseAvailable) {
                GoogleSignInButton(
                    label = GameStrings.signInWithGoogle(lang),
                    onAuthSuccess = {
                        errorMessage = null
                        onAuthSuccess()
                    },
                    onAuthError = { msg ->
                        errorMessage = msg
                    }
                )
            } else {
                Text(
                    text = GameStrings.offlineLocalModeHint(lang),
                    style = MaterialTheme.typography.bodySmall,
                    color = TacticalAmber,
                    textAlign = TextAlign.Center
                )
            }
            if (onContinueOffline != null) {
                OutlinedButton(
                    onClick = onContinueOffline,
                    border = BorderStroke(1.dp, SlateOliveBorderStrong),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("auth_continue_offline_btn")
                ) {
                    Text(
                        text = GameStrings.playOffline(lang),
                        color = TextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Surface(
            color = SlateOliveElevated.copy(alpha = 0.7f),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
        ) {
            Text(
                text = GameStrings.appSubtitle(lang),
                style = MaterialTheme.typography.bodySmall,
                color = TacticalAmber,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}
