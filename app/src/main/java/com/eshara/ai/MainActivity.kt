package com.eshara.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Matrix
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max

private val Black = Color(0xFF050505)
private val Panel = Color(0xFF141414)
private val Panel2 = Color(0xFF1D1D1D)
private val White = Color(0xFFF7F7F7)
private val Muted = Color(0xFF9A9A9A)
private val Neon = Color(0xFFB7FF00)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { EsharaApp() }
    }
}

private data class Point2(val x: Float, val y: Float)
private data class OverlayData(
    val hands: List<List<Point2>> = emptyList(),
    val pose: List<Point2> = emptyList(),
    val imageWidth: Int = 1,
    val imageHeight: Int = 1,
    val status: String = "وجّه يديك وكتفيك نحو الكاميرا"
)


private fun imageProxyToBitmap(image: ImageProxy): android.graphics.Bitmap {
    val width = image.width
    val height = image.height
    val ySize = width * height
    val nv21 = ByteArray(ySize + width * height / 2)
    val yPlane = image.planes[0]
    val uPlane = image.planes[1]
    val vPlane = image.planes[2]
    val yBuffer = yPlane.buffer
    val uBuffer = uPlane.buffer
    val vBuffer = vPlane.buffer

    var outputIndex = 0
    for (row in 0 until height) {
        val rowStart = row * yPlane.rowStride
        for (col in 0 until width) {
            nv21[outputIndex++] = yBuffer.get(rowStart + col * yPlane.pixelStride)
        }
    }

    val chromaHeight = height / 2
    val chromaWidth = width / 2
    for (row in 0 until chromaHeight) {
        for (col in 0 until chromaWidth) {
            val uIndex = row * uPlane.rowStride + col * uPlane.pixelStride
            val vIndex = row * vPlane.rowStride + col * vPlane.pixelStride
            nv21[outputIndex++] = vBuffer.get(vIndex)
            nv21[outputIndex++] = uBuffer.get(uIndex)
        }
    }

    val output = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
    val pixels = IntArray(width * height)
    var yIndex = 0
    var uvIndex = ySize
    for (row in 0 until height) {
        for (col in 0 until width) {
            val y = (nv21[yIndex].toInt() and 0xFF) - 16
            val chromaIndex = uvIndex + (col / 2) * 2
            val v = (nv21[chromaIndex].toInt() and 0xFF) - 128
            val u = (nv21[chromaIndex + 1].toInt() and 0xFF) - 128
            val yy = maxOf(0, y)
            val r = (1.164f * yy + 1.596f * v).toInt().coerceIn(0, 255)
            val g = (1.164f * yy - 0.813f * v - 0.391f * u).toInt().coerceIn(0, 255)
            val b = (1.164f * yy + 2.018f * u).toInt().coerceIn(0, 255)
            pixels[row * width + col] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            yIndex++
        }
        if (row % 2 == 1) uvIndex += width
    }
    output.setPixels(pixels, 0, width, 0, 0, width, height)
    return output
}

private class HandPoseAnalyzer(
    context: Context,
    private val onResult: (OverlayData) -> Unit
) : ImageAnalysis.Analyzer {
    private val appContext = context.applicationContext
    private val mainExecutor = ContextCompat.getMainExecutor(context)
    @Volatile private var closed = false
    private var handTask: HandLandmarker? = null
    private var poseTask: PoseLandmarker? = null
    private var frameCounter = 0
    private var cachedPose: List<Point2> = emptyList()

    private fun ensureTasks() {
        if (handTask == null) {
            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath("hand_landmarker.task").build())
                .setRunningMode(RunningMode.IMAGE)
                .setNumHands(2)
                .build()
            handTask = HandLandmarker.createFromOptions(appContext, options)
        }
        if (poseTask == null) {
            val options = PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath("pose_landmarker_lite.task").build())
                .setRunningMode(RunningMode.IMAGE)
                .setNumPoses(1)
                .build()
            poseTask = PoseLandmarker.createFromOptions(appContext, options)
        }
    }

    override fun analyze(image: ImageProxy) {
        if (closed) { image.close(); return }
        var upright: android.graphics.Bitmap? = null
        try {
            ensureTasks()
            val raw = imageProxyToBitmap(image)
            val matrix = Matrix().apply { postRotate(image.imageInfo.rotationDegrees.toFloat()) }
            upright = android.graphics.Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            if (upright !== raw) raw.recycle()
            val mpImage = BitmapImageBuilder(upright).build()
            val handResult = handTask!!.detect(mpImage)
            frameCounter++
            if (frameCounter % 3 == 0 || cachedPose.isEmpty()) {
                val poseResult = poseTask!!.detect(mpImage)
                cachedPose = poseResult.landmarks().firstOrNull()?.map { Point2(it.x(), it.y()) } ?: emptyList()
            }
            val hands = handResult.landmarks().map { hand ->
                hand.map { Point2(it.x(), it.y()) }
            }
            val pose = cachedPose
            val shouldersFound = pose.size > 12
            val status = when {
                hands.isNotEmpty() && shouldersFound -> "تم اكتشاف اليدين والكتفين"
                hands.isNotEmpty() -> "تم اكتشاف اليد — أظهر كتفيك"
                shouldersFound -> "تم اكتشاف الكتفين — أظهر يديك"
                else -> "قرّب يديك وأظهر الجزء العلوي من جسمك"
            }
            val data = OverlayData(hands, pose, upright.width, upright.height, status)
            mainExecutor.execute { if (!closed) onResult(data) }
        } catch (e: Exception) {
            mainExecutor.execute {
                if (!closed) onResult(OverlayData(status = "تعذّر تشغيل التتبّع"))
            }
        } finally {
            upright?.recycle()
            image.close()
        }
    }

    fun close() {
        closed = true
        try { handTask?.close() } catch (_: Exception) {}
        try { poseTask?.close() } catch (_: Exception) {}
    }
}

private val handEdges = listOf(
    0 to 1, 1 to 2, 2 to 3, 3 to 4,
    0 to 5, 5 to 6, 6 to 7, 7 to 8,
    5 to 9, 9 to 10, 10 to 11, 11 to 12,
    9 to 13, 13 to 14, 14 to 15, 15 to 16,
    13 to 17, 17 to 18, 18 to 19, 19 to 20,
    0 to 17, 5 to 9
)
private val poseEdges = listOf(11 to 12, 11 to 13, 13 to 15, 12 to 14, 14 to 16)

@Composable
private fun EsharaApp() {
    val context = LocalContext.current
    var cameraGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var spokenText by remember { mutableStateOf("") }
    var overlay by remember { mutableStateOf(OverlayData()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { cameraGranted = it }
    val tts = remember { TextToSpeech(context) {} }
    DisposableEffect(Unit) { onDispose { tts.shutdown() } }

    MaterialTheme(colorScheme = darkColorScheme(
        background = Black, surface = Panel, primary = Neon, onPrimary = Black,
        onBackground = White, onSurface = White, secondary = Neon
    )) {
        Column(
            Modifier.fillMaxSize().background(Black).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(48.dp).background(Neon, CircleShape), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.PanTool, contentDescription = null, tint = Black, modifier = Modifier.size(28.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text("إشارة", color = White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                    Text("ESHARA AI  •  تواصل بلا حواجز", color = Muted, fontSize = 11.sp, letterSpacing = 1.2.sp)
                }
                Surface(color = Panel2, shape = RoundedCornerShape(50)) {
                    Text("تجريبي", color = Neon, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("مترجم الحركة", color = White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                Text("ضع يديك وكتفيك داخل الإطار لعرض الهيكل الحركي مباشرة.", color = Muted, fontSize = 13.sp)
            }

            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(26.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Neon, modifier = Modifier.size(19.dp))
                        Text("الكاميرا والتتبّع الحي", color = White, fontWeight = FontWeight.SemiBold)
                    }
                    if (cameraGranted) {
                        CameraTracker(overlay = overlay, onData = { overlay = it }, modifier = Modifier.fillMaxWidth().height(440.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(8.dp).background(Neon, CircleShape))
                            Text(overlay.status, color = if (overlay.status.contains("تم اكتشاف")) Neon else Muted, fontSize = 12.sp)
                        }
                    } else {
                        Box(
                            Modifier.fillMaxWidth().height(250.dp).background(Panel2, RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Neon, modifier = Modifier.size(42.dp))
                                Text("اسمح بالكاميرا لبدء التتبّع", color = White)
                                Button(onClick = { permission.launch(Manifest.permission.CAMERA) }) { Text("تشغيل الكاميرا") }
                            }
                        }
                    }
                    Text("المعالجة تتم على الهاتف. النقاط والخطوط توضح المفاصل المكتشفة فقط، وليست ترجمة للإشارة.", color = Muted, fontSize = 11.sp)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(26.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = Neon)
                        Text("النص والصوت", color = White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    }
                    OutlinedTextField(
                        value = spokenText, onValueChange = { spokenText = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("اكتب جملة بالعربية") },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Neon, unfocusedBorderColor = Color.DarkGray,
                            focusedLabelColor = Neon, cursorColor = Neon
                        )
                    )
                    Button(
                        onClick = {
                            if (tts.isLanguageAvailable(Locale("ar")) >= TextToSpeech.LANG_AVAILABLE) tts.language = Locale("ar")
                            if (spokenText.isNotBlank()) tts.speak(spokenText, TextToSpeech.QUEUE_FLUSH, null, "eshara-text")
                        },
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("استمع إلى النص")
                    }
                }
            }
            Text("المرحلة الحالية: تتبّع بصري لليد والكتف. ترجمة لغة الإشارة المصرية إلى كلمات تحتاج لاحقًا نموذجًا مدرّبًا على إشارات مصرية موثّقة.", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun CameraTracker(overlay: OverlayData, onData: (OverlayData) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = context as androidx.lifecycle.LifecycleOwner
    val cameraExecutor: ExecutorService = remember { Executors.newSingleThreadExecutor() }
    val analyzer = remember(context) { HandPoseAnalyzer(context, onData) }
    DisposableEffect(analyzer) {
        onDispose {
            try { ProcessCameraProvider.getInstance(context).get().unbindAll() } catch (_: Exception) {}
            analyzer.close()
            cameraExecutor.shutdown()
        }
    }

    Box(modifier.background(Color.Black, RoundedCornerShape(20.dp))) {
        AndroidView(
            factory = { ctx ->
                PreviewView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                    val providerFuture = ProcessCameraProvider.getInstance(ctx)
                    providerFuture.addListener({
                        try {
                            val provider = providerFuture.get()
                            val preview = Preview.Builder().build().also { it.setSurfaceProvider(surfaceProvider) }
                            val analysis = ImageAnalysis.Builder()
                                .setTargetResolution(android.util.Size(480, 360))
                                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                                .build()
                            analysis.setAnalyzer(cameraExecutor, analyzer)
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_FRONT_CAMERA, preview, analysis)
                        } catch (e: Exception) {
                            onData(OverlayData(status = "تعذّر فتح الكاميرا"))
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        Canvas(Modifier.fillMaxSize()) {
            val data = overlay
            if (data.imageWidth > 1 && data.imageHeight > 1) {
                val scale = max(size.width / data.imageWidth, size.height / data.imageHeight)
                val scaledW = data.imageWidth * scale
                val scaledH = data.imageHeight * scale
                val offsetX = (size.width - scaledW) / 2f
                val offsetY = (size.height - scaledH) / 2f
                fun point(p: Point2): Offset {
                    val mirroredX = 1f - p.x
                    return Offset(offsetX + mirroredX * scaledW, offsetY + p.y * scaledH)
                }
                poseEdges.forEach { (a, b) ->
                    if (data.pose.size > maxOf(a, b)) {
                        val p1 = data.pose[a]; val p2 = data.pose[b]
                        if (p1.x in 0f..1f && p1.y in 0f..1f && p2.x in 0f..1f && p2.y in 0f..1f) {
                            drawLine(Neon, point(p1), point(p2), strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round)
                        }
                    }
                }
                data.pose.forEachIndexed { index, p ->
                    if (index in 11..16 && p.x in 0f..1f && p.y in 0f..1f) {
                        drawCircle(Neon, radius = if (index == 11 || index == 12) 7.dp.toPx() else 5.dp.toPx(), center = point(p))
                    }
                }
                data.hands.forEach { hand ->
                    handEdges.forEach { (a, b) ->
                        if (hand.size > maxOf(a, b)) drawLine(Neon, point(hand[a]), point(hand[b]), strokeWidth = 3.5.dp.toPx(), cap = StrokeCap.Round)
                    }
                    hand.forEach { p -> drawCircle(Neon, radius = 3.6.dp.toPx(), center = point(p)) }
                }
            }
        }
    }
}
