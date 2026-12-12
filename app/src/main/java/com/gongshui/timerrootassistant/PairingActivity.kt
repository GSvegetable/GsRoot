package com.gongshui.timerrootassistant

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gongshui.timerrootassistant.ui.GsRootTheme
import com.kyant.capsule.ContinuousRoundedRectangle
import io.github.neoruaa.glasmio.core.GlasmioTheme
import io.github.neoruaa.glasmio.core.IosTypography
import io.github.neoruaa.glasmio.glass.GlassSurface
import io.github.neoruaa.glasmio.glass.LocalBlurBackdrop
import io.github.neoruaa.glasmio.glass.LocalGlassBackdrop
import io.github.neoruaa.glasmio.glass.render.backdrops.emptyBackdrop
import io.github.neoruaa.glasmio.ui.GlasmioButton
import io.github.neoruaa.glasmio.ui.GlasmioTextField

/**
 * The pairing code, asked for in a window that floats over the system dialog.
 *
 * The system keeps its "pair device with pairing code" dialog on top, so the
 * code can only be typed from somewhere else.  This window is the somewhere
 * else: it stays above the system page and hands the port and the code back
 * to the activity that owns the wireless debugging channel.
 */
class PairingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val port = intent.getStringExtra(EXTRA_PORT).orEmpty()
        val code = intent.getStringExtra(EXTRA_CODE).orEmpty()
        setContent {
            GsRootTheme(isDark = isSystemInDarkTheme()) {
                PairingPanel(
                    initialPort = port,
                    initialCode = code,
                    onSubmit = { enteredPort, enteredCode ->
                        // The window was opened by the system, so the result goes
                        // back through a broadcast the activity listens for.
                        sendBroadcast(
                            Intent(ACTION_PAIR)
                                .setPackage(packageName)
                                .putExtra(EXTRA_PORT, enteredPort)
                                .putExtra(EXTRA_CODE, enteredCode),
                        )
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        const val ACTION_PAIR = "com.gongshui.timerrootassistant.action.PAIR"
        const val EXTRA_PORT = "pairing_port"
        const val EXTRA_CODE = "pairing_code"
    }
}

@Composable
private fun PairingPanel(
    initialPort: String,
    initialCode: String,
    onSubmit: (String, String) -> Unit,
) {
    val colors = GlasmioTheme.colors
    var port by remember { mutableStateOf(initialPort) }
    var code by remember { mutableStateOf(initialCode) }
    val backdrop = remember { emptyBackdrop() }
    CompositionLocalProvider(
        LocalGlassBackdrop provides backdrop,
        LocalBlurBackdrop provides backdrop,
    ) {
        Column(
            Modifier
                .widthIn(max = 380.dp)
                .padding(18.dp),
        ) {
            GlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = ContinuousRoundedRectangle(28.dp),
                backdrop = backdrop,
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        text = "无线配对",
                        style = IosTypography.title3,
                        color = colors.content,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "在系统的「使用配对码配对设备」窗口里读取端口与配对码，填在这里。",
                        style = IosTypography.subheadline,
                        color = colors.secondaryContent,
                    )
                    Spacer(Modifier.height(18.dp))
                    GlasmioTextField(
                        value = port,
                        onValueChange = { port = it },
                        placeholder = "配对端口",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Spacer(Modifier.height(10.dp))
                    GlasmioTextField(
                        value = code,
                        onValueChange = { code = it },
                        placeholder = "6 位配对码",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    Spacer(Modifier.height(18.dp))
                    GlasmioButton(
                        onClick = { onSubmit(port, code) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = "配对", style = IosTypography.headline, color = colors.accent)
                    }
                }
            }
        }
    }
}