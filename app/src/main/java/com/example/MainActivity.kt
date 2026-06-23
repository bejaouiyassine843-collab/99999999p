package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.database.Message
import com.example.data.database.Session
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.VoiceAssistantViewModel
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                        VoiceAssistantApp(
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceAssistantApp(
    modifier: Modifier = Modifier,
    viewModel: VoiceAssistantViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // State Collection
    val sessions by viewModel.allSessions.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val rmsDb by viewModel.rmsDb.collectAsStateWithLifecycle()
    val handsFreeMode by viewModel.handsFreeMode.collectAsStateWithLifecycle()
    val customApiKey by viewModel.customApiKey.collectAsStateWithLifecycle()
    val speed by viewModel.speed.collectAsStateWithLifecycle()
    val pitch by viewModel.pitch.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()

    // UI Panel States
    var showHistoryDrawer by remember { mutableStateOf(false) }
    var showSettingsDrawer by remember { mutableStateOf(false) }
    var isKeyboardInputMode by remember { mutableStateOf(false) }
    var textInputState by remember { mutableStateOf("") }

    // Audio recording permission state
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            Toast.makeText(context, "تم منح صلاحية تسجيل الصوت بنجاح", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "لا يمكن تشغيل المساعد الصوتي بدون صلاحية الميكروفون", Toast.LENGTH_LONG).show()
        }
    }

    // Auto scroll list state
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, isGenerating) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    // Error alert handling
    LaunchedEffect(errorMessage) {
        errorMessage?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.clearErrorMessage()
        }
    }

    // Professional Polish Light Theme Colors
    val bgMain = Color(0xFFFEF7FF)
    val textMain = Color(0xFF1D1B20)
    val textSub = Color(0xFF49454F)
    val accentPrimary = Color(0xFF6750A4)
    val accentSecondary = Color(0xFFE8DEF8)
    val accentTertiary = Color(0xFFD0BCFF)
    val accentDark = Color(0xFF4F378B)
    val footerBg = Color(0xFFF7F2FA)
    val navBarBg = Color(0xFFF3EDF7)
    val borderGrey = Color(0xFF79747E)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgMain)
    ) {
        // Main Content Column
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // 1. Customized Top Bar (Professional Polish)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IconButton(
                        onClick = { showHistoryDrawer = true },
                        modifier = Modifier
                            .size(40.dp)
                            .background(Color(0x0C6750A4), CircleShape)
                            .testTag("history_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = "سجل المحادثات",
                            tint = Color(0xFF49454F)
                        )
                    }
                    Text(
                        text = "المساعد الذكي",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF1D1B20)
                    )
                }

                // App Title / Persona state pill
                val personaLabel = when (activeSession?.persona) {
                    "translator" -> "مترجم فوري 🌐"
                    "therapist" -> "مرشد نفسى 💜"
                    "coder" -> "مستشار برمجة 💻"
                    else -> "مساعد عام 🤖"
                }
                Box(
                    modifier = Modifier
                        .background(Color(0xFFE8DEF8), RoundedCornerShape(12.dp))
                        .border(1.dp, Color(0xFFD0BCFF), RoundedCornerShape(12.dp))
                        .clickable { showSettingsDrawer = true }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("settings_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = personaLabel,
                            fontSize = 12.sp,
                            color = Color(0xFF4F378B),
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "الإعدادات",
                            tint = Color(0xFF4F378B),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Elegant, thin divider matching modern Material 3
            HorizontalDivider(color = Color(0xFFE8DEF8), thickness = 1.dp)

            // 2. Main Conversational Visualizer and Orb
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.0f),
                contentAlignment = Alignment.Center
            ) {
                AmbientVoiceOrb(
                    isRecording = isRecording,
                    isSpeaking = isSpeaking,
                    isGenerating = isGenerating,
                    rmsDb = rmsDb,
                    onOrbClicked = {
                        if (!hasMicPermission) {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            if (isRecording) {
                                viewModel.stopListening()
                            } else if (isSpeaking) {
                                viewModel.stopSpeaking()
                            } else {
                                viewModel.startListening()
                            }
                        }
                    }
                )
            }

            // Elegant, thin divider matching modern Material 3
            HorizontalDivider(color = Color(0xFFE8DEF8), thickness = 1.dp)

            // 3. Conversation Messages Thread (Professional Polish Style)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.2f)
                    .background(Color(0x056750A4))
            ) {
                if (messages.isEmpty() && !isGenerating) {
                    // Empty state visual
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "مايكروفون",
                            tint = Color(0xFFD0BCFF),
                            modifier = Modifier.size(64.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "ابدأ التحدث بالضغط على الميكروفون بالأعلى أو الأسفل",
                            color = Color(0xFF49454F),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "المساعد ناطق بالكامل ويدعم اللغة العربية بطلاقة",
                            color = Color(0xFF79747E),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(messages) { msg ->
                            ChatBubble(message = msg)
                        }

                        if (isGenerating) {
                            item {
                                AssistantThinkingBubble()
                            }
                        }
                    }
                }
            }

            // 4. Bottom Controls & Suggestions (Professional Polish Footer)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF7F2FA), RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Suggestions Horizontal Scroll Row
                val suggestions = listOf(
                    "اضبط تنبيه ⏰",
                    "ما حالة الطقس؟ ☀️",
                    "ترجم 'مرحباً' 🌐",
                    "قائمة التسوق 🛒",
                    "اكتب كود دالة بسيطة 💻",
                    "كيف أحسن مزاجي؟ 💜"
                )
                
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    items(suggestions) { text ->
                        Box(
                            modifier = Modifier
                                .background(Color.White, RoundedCornerShape(12.dp))
                                .border(1.dp, Color(0xFF79747E), RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.sendPrompt(text)
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = text,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color(0xFF49454F)
                            )
                        }
                    }
                }

                // Keyboard Input Area OR Hands-Free Audio State row
                AnimatedContent(
                    targetState = isKeyboardInputMode,
                    transitionSpec = { fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(220)) },
                    label = "input_mode_animation"
                ) { keyboardMode ->
                    if (keyboardMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextField(
                                value = textInputState,
                                onValueChange = { textInputState = it },
                                placeholder = { Text("اكتب رسالتك للمساعد هنا...", color = Color(0xFF79747E), fontSize = 13.sp) },
                                colors = TextFieldDefaults.colors(
                                    focusedTextColor = Color(0xFF1D1B20),
                                    unfocusedTextColor = Color(0xFF1D1B20),
                                    focusedContainerColor = Color(0xFFF3EDF7),
                                    unfocusedContainerColor = Color(0xFFF3EDF7),
                                    disabledContainerColor = Color(0xFFF3EDF7),
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("message_text_input"),
                                trailingIcon = {
                                    if (textInputState.isNotEmpty()) {
                                        IconButton(onClick = {
                                            viewModel.sendPrompt(textInputState)
                                            textInputState = ""
                                        }) {
                                            Icon(
                                                imageVector = Icons.Default.Send,
                                                contentDescription = "إرسال",
                                                tint = Color(0xFF6750A4)
                                            )
                                        }
                                    }
                                }
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val statusText = when {
                                isRecording -> "جاري الاستماع... 🗣️"
                                isGenerating -> "جاري التفكير... 🤖"
                                isSpeaking -> "جاري التحدث... 🔊"
                                else -> "جاهز للتحدث الآن"
                            }
                            Text(
                                text = statusText,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isRecording) Color(0xFFB3261E) else Color(0xFF49454F)
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.setHandsFreeMode(!handsFreeMode) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "المحادثة المستمرة 🗣️",
                                    color = if (handsFreeMode) Color(0xFF6750A4) else Color(0xFF49454F),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Switch(
                                    checked = handsFreeMode,
                                    onCheckedChange = { viewModel.setHandsFreeMode(it) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFF6750A4),
                                        checkedTrackColor = Color(0xFFE8DEF8),
                                        uncheckedThumbColor = Color(0xFF79747E),
                                        uncheckedTrackColor = Color(0xFFF3EDF7)
                                    ),
                                    modifier = Modifier.scale(0.8f).testTag("hands_free_switch")
                                )
                            }
                        }
                    }
                }

                // Interactive 4-Tab Control Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .background(Color(0xFFF3EDF7), RoundedCornerShape(32.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceAround
                ) {
                    IconButton(
                        onClick = { showHistoryDrawer = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "السجل",
                                tint = Color(0xFF49454F),
                                modifier = Modifier.size(22.dp)
                            )
                            Text("السجل", fontSize = 9.sp, color = Color(0xFF49454F), fontWeight = FontWeight.Medium)
                        }
                    }

                    IconButton(
                        onClick = { viewModel.startNewSession() },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "محادثة جديدة",
                                tint = Color(0xFF49454F),
                                modifier = Modifier.size(22.dp)
                            )
                            Text("جديد", fontSize = 9.sp, color = Color(0xFF49454F), fontWeight = FontWeight.Medium)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = if (isRecording) {
                                        listOf(Color(0xFFB3261E), Color(0xFF8C1D18))
                                    } else {
                                        listOf(Color(0xFF6750A4), Color(0xFF4F378B))
                                    }
                                )
                            )
                            .clickable {
                                if (!hasMicPermission) {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    if (isRecording) {
                                        viewModel.stopListening()
                                    } else {
                                        viewModel.startListening()
                                    }
                                }
                            }
                            .testTag("mic_trigger_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = "تسجيل صوتي",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    IconButton(
                        onClick = { isKeyboardInputMode = !isKeyboardInputMode },
                        modifier = Modifier.size(48.dp).testTag("keyboard_toggle")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (isKeyboardInputMode) Icons.Default.Mic else Icons.Default.Keyboard,
                                contentDescription = "تغيير وضع الإدخال",
                                tint = if (isKeyboardInputMode) Color(0xFF6750A4) else Color(0xFF49454F),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = if (isKeyboardInputMode) "صوت" else "كتابة",
                                fontSize = 9.sp,
                                color = if (isKeyboardInputMode) Color(0xFF6750A4) else Color(0xFF49454F),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    IconButton(
                        onClick = { showSettingsDrawer = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "الإعدادات",
                                tint = Color(0xFF49454F),
                                modifier = Modifier.size(22.dp)
                            )
                            Text("الإعدادات", fontSize = 9.sp, color = Color(0xFF49454F), fontWeight = FontWeight.Medium)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .width(100.dp)
                        .height(4.dp)
                        .background(Color(0xFF1D1B20).copy(alpha = 0.15f), CircleShape)
                        .align(Alignment.CenterHorizontally)
                )
            }
        }

        // --- Side drawers Overlay Implementations ---

        // 1. Sliding History Drawer
        AnimatedVisibility(
            visible = showHistoryDrawer,
            enter = slideInHorizontally(initialOffsetX = { -it }),
            exit = slideOutHorizontally(targetOffsetX = { -it })
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showHistoryDrawer = false }
            ) {
                // Drawer content card
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.8f)
                        .background(Color(0xFFFEF7FF))
                        .padding(16.dp)
                        .clickable(enabled = false) {} // block click propagation
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "سجل المحادثات 📁",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D1B20)
                        )
                        IconButton(onClick = { showHistoryDrawer = false }) {
                            Icon(Icons.Default.Close, "إغلاق", tint = Color(0xFF49454F))
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            viewModel.startNewSession()
                            showHistoryDrawer = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6750A4)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("new_chat_button")
                    ) {
                        Icon(Icons.Default.Add, "محادثة جديدة")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("محادثة صوتية جديدة", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // List of past sessions
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(sessions) { session ->
                            val isActive = session.id == activeSession?.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isActive) Color(0xFFE8DEF8) else Color(0xFFF3EDF7))
                                    .border(
                                        width = 1.dp,
                                        color = if (isActive) Color(0xFFD0BCFF) else Color.Transparent,
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                    .clickable {
                                        viewModel.selectSession(session)
                                        showHistoryDrawer = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (session.persona == "translator") Icons.Default.Translate
                                        else if (session.persona == "therapist") Icons.Default.Favorite
                                        else if (session.persona == "coder") Icons.Default.Code
                                        else Icons.Default.Chat,
                                        contentDescription = "جلسة",
                                        tint = if (isActive) Color(0xFF4F378B) else Color(0xFF49454F),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = session.title,
                                        color = if (isActive) Color(0xFF1D1B20) else Color(0xFF49454F),
                                        fontSize = 13.sp,
                                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (sessions.size > 1) {
                                    IconButton(
                                        onClick = { viewModel.deleteSession(session.id) },
                                        modifier = Modifier.size(32.dp).testTag("delete_session_${session.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "حذف",
                                            tint = Color(0xFFB3261E),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Text(
                        text = "صمم بكل حب في AI Studio",
                        color = Color(0xFF79747E),
                        fontSize = 10.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // 2. Sliding Settings Drawer
        AnimatedVisibility(
            visible = showSettingsDrawer,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it })
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showSettingsDrawer = false }
            ) {
                // Drawer content card (slid from left/right)
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.85f)
                        .background(Color(0xFFFEF7FF))
                        .padding(18.dp)
                        .align(Alignment.CenterEnd)
                        .clickable(enabled = false) {} // block click propagation
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "إعدادات المساعد ⚙️",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D1B20)
                        )
                        IconButton(onClick = { showSettingsDrawer = false }) {
                            Icon(Icons.Default.Close, "إغلاق", tint = Color(0xFF49454F))
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // API Key custom setting
                    Text(
                        text = "مفتاح API الخاص بـ Gemini (اختياري)",
                        color = Color(0xFF6750A4),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TextField(
                        value = customApiKey,
                        onValueChange = { viewModel.updateApiKey(it) },
                        placeholder = { Text("أدخل مفتاح Gemini API...", fontSize = 11.sp) },
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = Color(0xFF1D1B20),
                            unfocusedTextColor = Color(0xFF1D1B20),
                            focusedContainerColor = Color(0xFFF3EDF7),
                            unfocusedContainerColor = Color(0xFFF3EDF7),
                            focusedIndicatorColor = Color(0xFF6750A4)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().testTag("api_key_input")
                    )
                    Text(
                        text = "ملاحظة: إذا تركت فارغاً، سيتم استخدام مفتاح بيئة التطوير المدمج تلقائياً.",
                        color = Color(0xFF79747E),
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    // Persona Selector
                    Text(
                        text = "نمط شخصية المساعد:",
                        color = Color(0xFF6750A4),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    val personas = listOf(
                        Triple("default", "مساعد عام 🤖", Color(0xFF6750A4)),
                        Triple("translator", "مترجم فوري 🌐", Color(0xFF6750A4)),
                        Triple("therapist", "مستشار مرشد 💜", Color(0xFF6750A4)),
                        Triple("coder", "خبير برمجي 💻", Color(0xFF6750A4))
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        personas.forEach { (personaId, label, color) ->
                            val isSelected = activeSession?.persona == personaId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Color(0xFFE8DEF8) else Color(0xFFF3EDF7))
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) Color(0xFFD0BCFF) else Color.Transparent,
                                        shape = RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        viewModel.setPersona(personaId)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = { viewModel.setPersona(personaId) },
                                    colors = RadioButtonDefaults.colors(selectedColor = color)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(label, color = Color(0xFF1D1B20), fontSize = 13.sp)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Voice controls speed and pitch
                    Text(
                        text = "إعدادات نطق الصوت (TTS):",
                        color = Color(0xFF6750A4),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Speed slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("سرعة الإلقاء: ${String.format("%.1f", speed)}x", color = Color(0xFF49454F), fontSize = 11.sp)
                    }
                    Slider(
                        value = speed,
                        onValueChange = { viewModel.updateVoiceSettings(it, pitch) },
                        valueRange = 0.5f..2.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF6750A4),
                            activeTrackColor = Color(0xFFD0BCFF)
                        )
                    )

                    // Pitch slider
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("حدة الصوت: ${String.format("%.1f", pitch)}x", color = Color(0xFF49454F), fontSize = 11.sp)
                    }
                    Slider(
                        value = pitch,
                        onValueChange = { viewModel.updateVoiceSettings(speed, it) },
                        valueRange = 0.5f..1.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFF6750A4),
                            activeTrackColor = Color(0xFFD0BCFF)
                        )
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    // Reset and Clear
                    Button(
                        onClick = {
                            viewModel.startNewSession()
                            showSettingsDrawer = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE8DEF8)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("محادثة فارغة جديدة", color = Color(0xFF4F378B), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

/**
 * Animated Ambient AI Voice Orb in the center of the screen.
 * Draws different visual states:
 * - Idle: Breathing glowing sphere using the custom generated high-tech asset as a mask or backdrop.
 * - Recording (Listening): Animates fluctuating vertical wave bars whose heights correspond to the mic input rmsDb.
 * - Generating (AI is processing): Spins energy-efficient circular neon dots.
 * - Speaking (TTS is talking): Generates expanding glowing acoustic concentric circular ripples.
 */
@Composable
fun AmbientVoiceOrb(
    isRecording: Boolean,
    isSpeaking: Boolean,
    isGenerating: Boolean,
    rmsDb: Float,
    onOrbClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "orb_anims")
    
    // Breathing scale for idle state
    val breatheScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.05f,
        animationSpec = infiniteSpec(1800),
        label = "orb_breathe"
    )

    // Glow intensity
    val glowIntensity by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0.9f,
        animationSpec = infiniteSpec(1400),
        label = "orb_glow"
    )

    // Rotation angle for thinking state
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_spin"
    )

    Box(
        modifier = modifier
            .size(240.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onOrbClicked
            ),
        contentAlignment = Alignment.Center
    ) {
        // 1. Decorative Glow Backdrop
        Box(
            modifier = Modifier
                .size(190.dp)
                .drawBehind {
                    val color = when {
                        isRecording -> Color(0xFFB3261E)
                        isGenerating -> Color(0xFF6750A4)
                        isSpeaking -> Color(0xFF4F378B)
                        else -> Color(0xFF6750A4)
                    }
                    drawCircle(
                        color = color.copy(alpha = 0.12f * glowIntensity),
                        radius = size.width * (0.6f + if (isRecording) (rmsDb + 2f).coerceAtLeast(0f) * 0.02f else 0f)
                    )
                }
        )

        // 2. Glowing Expandable Acoustic Ripples (Speaking state)
        if (isSpeaking) {
            val rippleCount = 3
            for (i in 0 until rippleCount) {
                val rippleDelay = i * 600
                val rippleScale by infiniteTransition.animateFloat(
                    initialValue = 0.7f,
                    targetValue = 1.4f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1800, delayMillis = rippleDelay, easing = LinearOutSlowInEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "ripple_scale_$i"
                )
                val rippleAlpha by infiniteTransition.animateFloat(
                    initialValue = 0.6f,
                    targetValue = 0f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1800, delayMillis = rippleDelay, easing = LinearOutSlowInEasing),
                        repeatMode = RepeatMode.Restart
                    ),
                    label = "ripple_alpha_$i"
                )

                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .scale(rippleScale)
                        .drawBehind {
                            drawCircle(
                                color = Color(0xFF6750A4).copy(alpha = rippleAlpha),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                )
            }
        }

        // 3. Spinning particles/Ring (Generating AI Thinking State)
        if (isGenerating) {
            Canvas(
                modifier = Modifier
                    .size(180.dp)
                    .rotate(spinAngle)
            ) {
                val center = Offset(size.width / 2, size.height / 2)
                val dotRadius = 6.dp.toPx()
                val orbitRadius = size.width / 2 - 12.dp.toPx()
                for (i in 0 until 8) {
                    val angle = i * (2 * Math.PI / 8)
                    val x = center.x + orbitRadius * cos(angle).toFloat()
                    val y = center.y + orbitRadius * sin(angle).toFloat()
                    val alpha = (i + 1) / 8f
                    drawCircle(
                        color = Color(0xFF6750A4).copy(alpha = alpha),
                        radius = dotRadius,
                        center = Offset(x, y)
                    )
                }
            }
        }

        // 4. Reactive Real-time Decibel Soundwaves (Recording state)
        if (isRecording) {
            Canvas(
                modifier = Modifier.size(180.dp)
            ) {
                val barCount = 7
                val spaceBetween = 8.dp.toPx()
                val barWidth = 6.dp.toPx()
                val totalWidth = barCount * barWidth + (barCount - 1) * spaceBetween
                val startX = (size.width - totalWidth) / 2
                val centerY = size.height / 2

                // Map rmsDb (-2 to 10+) to visual scaling
                val dbScalar = (rmsDb + 2f).coerceAtLeast(0f) / 12f
                
                for (i in 0 until barCount) {
                    // Create standard soundwave symmetry: tallest in center
                    val positionFactor = 1f - Math.abs(i - (barCount / 2)) / (barCount / 2f)
                    val targetHeight = 12.dp.toPx() + (60.dp.toPx() * positionFactor * dbScalar)
                    
                    // Add subtle flutter
                    val timeScale = System.currentTimeMillis() / 80.0
                    val waveFlutter = sin(timeScale + i).toFloat() * 10.dp.toPx()
                    val finalHeight = (targetHeight + waveFlutter).coerceIn(12.dp.toPx(), 90.dp.toPx())

                    val x = startX + i * (barWidth + spaceBetween)
                    val topY = centerY - finalHeight / 2
                    val bottomY = centerY + finalHeight / 2

                    drawLine(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFFB3261E), Color(0xFF6750A4), Color(0xFFD0BCFF))
                        ),
                        start = Offset(x + barWidth / 2, topY),
                        end = Offset(x + barWidth / 2, bottomY),
                        strokeWidth = barWidth,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        // 5. Core Image-backed Glowing Orb (Idle/Base state)
        Box(
            modifier = Modifier
                .size(130.dp)
                .scale(if (isRecording || isSpeaking || isGenerating) 0.9f else breatheScale)
                .clip(CircleShape)
                .border(
                    width = 2.dp,
                    color = when {
                        isRecording -> Color(0xFFB3261E)
                        isSpeaking -> Color(0xFF4F378B)
                        isGenerating -> Color(0xFF6750A4)
                        else -> Color(0xFF6750A4)
                    },
                    shape = CircleShape
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_assistant_orb_1782245475407),
                contentDescription = "المساعد الصوتي المضيء",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun infiniteSpec(duration: Int) = infiniteRepeatable<Float>(
    animation = tween(duration, easing = EaseInOutSine),
    repeatMode = RepeatMode.Reverse
)

@Composable
fun ChatBubble(message: Message) {
    val isUser = message.sender == "user"
    
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) Color(0xFF6750A4) else Color(0xFFE8DEF8)
            ),
            modifier = Modifier
                .widthIn(max = 280.dp)
                .testTag("chat_bubble_${message.id}")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = message.text,
                    color = if (isUser) Color.White else Color(0xFF1D1B20),
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Composable
fun AssistantThinkingBubble() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        Card(
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF3EDF7)),
            modifier = Modifier
                .widthIn(max = 120.dp)
                .border(1.dp, Color(0xFFE8DEF8), RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text("جاري التفكير...", color = Color(0xFF49454F), fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(text = "Hello $name!", modifier = modifier)
}

