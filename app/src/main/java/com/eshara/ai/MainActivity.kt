package com.eshara.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import java.util.Locale

private val Black = Color(0xFF000000)
private val Panel = Color(0xFF171717)
private val White = Color(0xFFFFFFFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { EsharaApp() }
    }
}

@Composable
fun EsharaApp() {
    val context = LocalContext.current
    var cameraGranted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    var spokenText by remember { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cameraGranted = it }
    val tts = remember { TextToSpeech(context) {} }
    DisposableEffect(Unit) { onDispose { tts.shutdown() } }

    MaterialTheme(colorScheme = darkColorScheme(background = Black, surface = Panel, primary = White, onPrimary = Black, onBackground = White, onSurface = White)) {
        Column(Modifier.fillMaxSize().background(Black).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("إشارة", style = MaterialTheme.typography.headlineLarge, color = White)
            Text("Eshara AI • ترجمة وتواصل بلغة الإشارة", color = Color.LightGray)
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("ترجمة لغة الإشارة", style = MaterialTheme.typography.titleLarge, color = White)
                    if (cameraGranted) {
                        AndroidView(factory = { ctx ->
                            val view = PreviewView(ctx).apply { layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 560) }
                            val future = ProcessCameraProvider.getInstance(ctx)
                            future.addListener({
                                val provider = future.get()
                                val preview = Preview.Builder().build().also { it.setSurfaceProvider(view.surfaceProvider) }
                                try {
                                    provider.unbindAll()
                                    provider.bindToLifecycle(context as androidx.lifecycle.LifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview)
                                } catch (_: Exception) { }
                            }, ContextCompat.getMainExecutor(ctx))
                            view
                        }, modifier = Modifier.fillMaxWidth().height(260.dp))
                    } else {
                        Text("اسمح باستخدام الكاميرا لعرض اليد أمامها.", color = Color.LightGray)
                        Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("السماح بالكاميرا") }
                    }
                    Text("معاينة الكاميرا فقط — التعرف على الإشارات لم يُدمج بعد.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(24.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("النص والصوت", style = MaterialTheme.typography.titleLarge, color = White)
                    OutlinedTextField(value = spokenText, onValueChange = { spokenText = it }, modifier = Modifier.fillMaxWidth(), label = { Text("اكتب النص بالعربية") })
                    Button(onClick = {
                        if (tts.isLanguageAvailable(Locale("ar")) >= TextToSpeech.LANG_AVAILABLE) tts.language = Locale("ar")
                        if (spokenText.isNotBlank()) tts.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "eshara-text")
                    }, modifier = Modifier.fillMaxWidth()) { Text("استمع إلى النص") }
                }
            }
            Text("هذه نسخة تأسيسية. الترجمة الحقيقية للغة الإشارة المصرية تتطلب بيانات موثقة ونموذجًا مدرّبًا واختبارات مع مختصين ومستخدمين صُم.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        }
    }
}
