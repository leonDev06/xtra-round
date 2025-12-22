/* While this template provides a good starting point for using Wear Compose, you can always
 * take a look at https://github.com/android/wear-os-samples/tree/main/ComposeStarter to find the
 * most up to date changes to the libraries and their usages.
 */

package com.example.wearosapp.presentation

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.AutoCenteringParams
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.ScalingLazyListState
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import androidx.wear.compose.material.Vignette
import androidx.wear.compose.material.VignettePosition
import com.example.wearosapp.BuildConfig
import com.example.wearosapp.R
import com.example.wearosapp.device.model.DeviceInfoProvider
import com.example.wearosapp.device.viewmodel.MessageViewModel
import com.example.wearosapp.device.model.Notification
import com.example.wearosapp.device.viewmodel.RegistrationViewModel
import com.example.wearosapp.network.http.ApiClient
import com.example.wearosapp.network.model.MessageReplyResponse
import com.example.wearosapp.network.model.request.ReplyRequest
import com.example.wearosapp.network.service.RegistrationService
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import dagger.hilt.android.AndroidEntryPoint
import io.ktor.client.call.body
import io.ktor.client.request.headers
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var registrationService: RegistrationService

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setTheme(android.R.style.Theme_DeviceDefault)

        verifyPostNotificationPermissionIsAllowed()

        setContent {
            val registrationViewModel: RegistrationViewModel = hiltViewModel()

            // Collect state from ViewModel
            val registrationStatus by registrationViewModel.isRegistered.collectAsStateWithLifecycle()

            when (registrationStatus) {
                null -> LoadingScreen()
                false -> UnrecognizedDeviceScreen(
                    onTapToContinue = { registrationViewModel.checkRegistration() }
                )
                true -> {
                    val messageViewModel: MessageViewModel = hiltViewModel()
                    MessageScreen(messageViewModel)
                }
            }
        }
    }

    @Composable
    fun LoadingScreen() {
        // Box fills the whole screen and centers the content
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            // Simple indeterminate spinning circle
            CircularProgressIndicator()
        }
    }

    private fun verifyPostNotificationPermissionIsAllowed(){
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = "android.permission.POST_NOTIFICATIONS" // Safe fallback
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(permission), 1001)
            }
        }
    }

    // Simple Composable Screen to host the list
    @Composable
    fun MessageScreen(messageViewModel: MessageViewModel) {
        val messages = messageViewModel.messages

        val listState = rememberScalingLazyListState()

        Scaffold(
            timeText = { TimeText() },
            vignette = { Vignette(vignettePosition = VignettePosition.TopAndBottom) },
            positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
        ) {
            MessageList(messages = messages,
                        listState = listState,
                        onDismissMessage = { messageViewModel.dismissMessage(it) })
        }
    }

    @Composable
    fun MessageList(
        messages: List<Notification>,
        listState: ScalingLazyListState,
        modifier: Modifier = Modifier,
        onDismissMessage: (Notification) -> Unit
    ) {
        if (messages.isEmpty()) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .background(Color.Blue),
                contentAlignment = Alignment.Center
            ) {
                // Background image
                Image(
                    painter = painterResource(id = R.drawable.xtra_logo),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }

            return
        }

        ScalingLazyColumn(
            modifier = modifier.fillMaxSize(),
            state = listState,
            autoCentering = AutoCenteringParams(itemIndex = 0),
            contentPadding = PaddingValues(vertical = 8.dp)
        ) {
            items(messages, key = { it.id }) { message ->
                MessageRow(message = message, onButtonClicked = {
                        label ->
                            Log.i("MAIN_ACTIVITY", String.format("Button clicked: %s", "Button clicked: $label" ))
                            if (label != "Dismiss") {
                                CoroutineScope(Dispatchers.IO).launch {
                                    sendReply(label, message.id)
                                }
                            }
                            onDismissMessage(message)
                })
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }

    suspend fun sendReply(buttonPressed: String, messageId: Int){
        try {
            val client = ApiClient.default

            val response = client.post("/api/scratch/reply/$messageId"){
                contentType(ContentType.Application.Json)
                headers{
                    append("apiKey", BuildConfig.API_KEY)
                }

                setBody(ReplyRequest(buttonPressed))
            }.body<MessageReplyResponse>()

            Log.i("MAIN_ACTIVITY", "API call responded with: ${Json.encodeToString(response)}")


        } catch (e: Exception) {
            e.printStackTrace() // swap with logging if needed
        }
    }



    @Composable
    fun MessageRow(
        message: Notification,
        modifier: Modifier = Modifier,
        onButtonClicked: (buttonAction: String) -> Unit = {}
    ) {


        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp) // Prevent clipping on round screens
        ) {
            Card(
                onClick = {

                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Caption
                    if (message.caption.isNotBlank()) {
                        Text(
                            text = message.caption,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    // Message
                    Text(
                        text = message.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    val buttons = mutableListOf<String>()

                    if (message.button1.isNotEmpty()) {
                        buttons.add(message.button1)
                    }
                    if (message.button2.isNotEmpty()) {
                        buttons.add(message.button2)
                    }
                    if (message.button3.isNotEmpty()) {
                        buttons.add(message.button3)
                    }

                    // Buttons (stacked vertically)
                    if (buttons.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            buttons.forEach { buttonLabel ->
                                androidx.wear.compose.material.Button(
                                    onClick = { onButtonClicked(buttonLabel) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = buttonLabel.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun UnrecognizedDeviceScreen(onTapToContinue: () -> Unit) {
        val qrCodeBitmap = remember {
            generateQrCodeBitmap("${DeviceInfoProvider.androidId};${DeviceInfoProvider.fcmToken}")
        }

        // Wrap in a Box that is clickable
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .clickable { onTapToContinue() } // Trigger the registration check on tap
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    bitmap = qrCodeBitmap,
                    contentDescription = "Device ID QR Code",
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .aspectRatio(1f),
                    contentScale = ContentScale.Fit
                )

                Text(
                    text = "Scan and Tap to Continue",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    textAlign = TextAlign.Center,
                    color = Color.Black
                )

                Text(
                    text = "Ensure device is registered first",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    // Helper function to generate a QR code bitmap
    fun generateQrCodeBitmap(text: String): androidx.compose.ui.graphics.ImageBitmap {
        val size = 512 // The size of the QR code image in pixels
        val qrCodeWriter = QRCodeWriter()

        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H, // Higher error correction level
            EncodeHintType.CHARACTER_SET to "UTF-8"
        )

        val bitMatrix = qrCodeWriter.encode(text, BarcodeFormat.QR_CODE, size, size, hints)

        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                pixels[y * size + x] = if (bitMatrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE
            }
        }

        val bitmap = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
        bitmap.setPixels(pixels, 0, size, 0, 0, size, size)

        return bitmap.asImageBitmap()
    }
}