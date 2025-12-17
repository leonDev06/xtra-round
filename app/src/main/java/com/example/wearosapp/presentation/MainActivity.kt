/* While this template provides a good starting point for using Wear Compose, you can always
 * take a look at https://github.com/android/wear-os-samples/tree/main/ComposeStarter to find the
 * most up to date changes to the libraries and their usages.
 */

package com.example.wearosapp.presentation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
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
import com.example.wearosapp.device.foreground.MqttForegroundService
import com.example.wearosapp.device.model.CachedIotHubConfig
import com.example.wearosapp.device.model.DeviceInfoProvider
import com.example.wearosapp.device.model.MessageViewModel
import com.example.wearosapp.device.model.Notification
import com.example.wearosapp.device.util.LocalConfigStorage
import com.example.wearosapp.network.model.MessageReplyResponse
import com.example.wearosapp.network.model.request.ReplyRequest
import com.example.wearosapp.presentation.theme.WearOsAppTheme
import com.google.firebase.messaging.FirebaseMessaging
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.headers
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

class MainActivity : ComponentActivity() {

    private lateinit var isMqttConnected: MutableState<Boolean>
    private lateinit var configState: MutableState<CachedIotHubConfig?>


    // BroadcastReceiver to listen for connection status changes
    private val connectionStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == MqttForegroundService.ACTION_MQTT_CONNECTION_STATUS) {
                val connected = intent.getBooleanExtra(MqttForegroundService.EXTRA_MQTT_IS_CONNECTED, false)
                Log.d("MainActivity", "Received MQTT connection status: $connected")
                if (::isMqttConnected.isInitialized) {
                    isMqttConnected.value = connected
                }

                if (connected && ::configState.isInitialized) {
                    // When connected, try reloading the config from storage
                    val newConfig = LocalConfigStorage.load(this@MainActivity)
                    if (newConfig != null) {
                        // Update the state. This will trigger recomposition.
                        configState.value = newConfig
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(MqttForegroundService.ACTION_MQTT_CONNECTION_STATUS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(connectionStatusReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(connectionStatusReceiver, filter, RECEIVER_NOT_EXPORTED)
        }
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(connectionStatusReceiver)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()

        super.onCreate(savedInstanceState)

        setTheme(android.R.style.Theme_DeviceDefault)

        verifyPostNotificationPermissionIsAllowed()

        MqttForegroundService.start(this)

        // Keeps the screen on
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        subscribeToPushNotifiationKeepAlive()

        setContent {
            // Load initial config
            configState = remember { mutableStateOf(LocalConfigStorage.load(baseContext)) }
            val messageViewModel: MessageViewModel = viewModel()

            WearOsAppTheme {
                // If there's no initial config, show UnrecognizedDeviceScreen
                if (configState.value == null) {
                    UnrecognizedDeviceScreen()
                } else {
                    MessageScreen(messageViewModel = messageViewModel)
                }
            }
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

    private fun subscribeToPushNotifiationKeepAlive(){
        FirebaseMessaging.getInstance().subscribeToTopic("keep-alive")
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Log.d("FCM", "Subscribed to topic: keep-alive")
                } else {
                    Log.e("FCM", "Topic subscription failed", task.exception)
                }
            }
    }

    fun isFirstTimeInitialization(): Boolean{
        val prefs = getSharedPreferences("app_config", Context.MODE_PRIVATE)
        val serviceHasBeenInitiatedByApp = prefs.getBoolean("on_first_time_init", false)

        return serviceHasBeenInitiatedByApp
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
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No messages yet.", textAlign = TextAlign.Center)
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
            val client = HttpClient(OkHttp) {
                install(ContentNegotiation) {
                    json(Json { ignoreUnknownKeys = true })
                }
            }

            val response = client.post("${DeviceInfoProvider.configApiUrl}/api/scratch/reply/$messageId"){
                contentType(ContentType.Application.Json)
                headers{
                    append("tenantID", "1")
                    append("apiKey", "xtra")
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

                    // Buttons (stacked vertically)
                    if (message.buttons.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            message.buttons.forEach { buttonLabel ->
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
    fun UnrecognizedDeviceScreen() {
        // Generate the QR code from the Android ID.
        // remember ensures the bitmap is not regenerated on every recomposition.
        val qrCodeBitmap = remember {
            generateQrCodeBitmap(DeviceInfoProvider.androidId)
        }

        // A white background is better for QR code readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .padding(24.dp), // Add padding so the QR code isn't at the screen edge
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Display the QR Code
                Image(
                    bitmap = qrCodeBitmap,
                    contentDescription = "Device ID QR Code", // For accessibility
                    modifier = Modifier
                        .fillMaxWidth(0.85f) // Use a fraction of the width to keep it centered and padded
                        .aspectRatio(1f), // Ensure the image is square
                    contentScale = ContentScale.Fit
                )

                // Optionally, you can still display the text ID below the QR code
                Text(
                    text = "Scan to Pair",
                    style = MaterialTheme.typography.titleSmall,
                    textAlign = TextAlign.Center,
                    color = Color.Black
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