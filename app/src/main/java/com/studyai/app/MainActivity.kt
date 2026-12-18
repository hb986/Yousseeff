package com.studyai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF111329)
private val Purple = Color(0xFF8067F5)
private val Muted = Color(0xFFB8B8D0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StudyAiApp() }
    }
}

@Composable
fun StudyAiApp() {
    var page by remember { mutableStateOf("الرئيسية") }
    MaterialTheme(colorScheme = darkColorScheme(primary = Purple, background = Navy, surface = Color(0xFF20213D))) {
        Scaffold(containerColor = Navy, bottomBar = {
            NavigationBar(containerColor = Color(0xFF191A33)) {
                listOf("الرئيسية", "المواد", "Gemini", "التركيز").forEach { item ->
                    NavigationBarItem(selected = page == item, onClick = { page = item },
                        icon = { Text(when(item) { "الرئيسية" -> "⌂"; "المواد" -> "▤"; "Gemini" -> "✦"; else -> "◷" }) },
                        label = { Text(item) })
                }
            }
        }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item { Spacer(Modifier.height(12.dp)); Text("STUDY AI", color = Purple, fontSize = 14.sp, fontWeight = FontWeight.Bold); Text("أهلاً بك 👋", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold); Text("خلّي مذاكرتك أذكى كل يوم", color = Muted) }
                when (page) {
                    "الرئيسية" -> {
                        item { InfoCard("لوحة تقدمك", "ابدأ بإضافة درجاتك وموادك لعرض تحليلك الدراسي.") }
                        item { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { SmallCard("المذاكرة", "خطط لوقتك", Modifier.weight(1f)); SmallCard("مانع التشتت", "نظّم استخدامك", Modifier.weight(1f)) } }
                        item { InfoCard("مساعد Gemini", "اربط Gemini من إعدادات المشروع لتفعيل التحليل والشرح الذكي.") }
                        item { InfoCard("ابدأ الآن", "اختار قسماً من الشريط السفلي للتنقل بين أقسام التطبيق.") }
                    }
                    "المواد" -> item { InfoCard("المواد والدرجات", "قسم المواد جاهز للتطوير. إضافة الدرجات والتحليلات السحابية ستُفعّل مع قاعدة البيانات.") }
                    "Gemini" -> item { InfoCard("مدرس Gemini", "الاتصال بـ Gemini غير مفعّل بعد. يلزم إعداد Firebase AI Logic وربط تطبيق Android بمشروع Firebase.") }
                    else -> item { InfoCard("وضع التركيز", "حدد هدفاً للمذاكرة وقلل المشتتات. مراقبة التطبيقات وقفلها تحتاج صلاحيات Android وإعداداً إضافياً.") }
                }
                item { Text("الإصدار الأولي • 1.0", color = Muted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 12.dp)) }
            }
        }
    }
}

@Composable
fun InfoCard(title: String, body: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF20213D)), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text(body, color = Muted, lineHeight = 22.sp)
        }
    }
}

@Composable
fun SmallCard(title: String, body: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color(0xFF29264D)), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold)
            Text(body, color = Muted, fontSize = 12.sp)
        }
    }
}
