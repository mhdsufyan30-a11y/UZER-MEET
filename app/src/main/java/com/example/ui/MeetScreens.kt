package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ChatMessage
import com.example.MeetUiState
import com.example.MeetViewModel
import com.example.Participant
import com.example.data.Meeting
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// Formats
private val timeFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())

@Composable
fun MainNavigationContainer(
    viewModel: MeetViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsState()
    var currentScreen by remember { mutableStateOf("login") }

    LaunchedEffect(uiState.currentUser, uiState.isGuest) {
        if (uiState.currentMeetingCode != null && uiState.isInMeeting) {
            currentScreen = "meeting"
        } else if (uiState.currentUser != null || uiState.isGuest) {
            currentScreen = "home"
        } else {
            currentScreen = "login"
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (currentScreen) {
            "login" -> LoginScreen(
                viewModel = viewModel,
                onNavigateToRegister = { currentScreen = "register" }
            )
            "register" -> RegisterScreen(
                viewModel = viewModel,
                onNavigateToLogin = { currentScreen = "login" }
            )
            "home" -> HomeScreen(viewModel = viewModel)
            "meeting" -> MeetingRoomScreen(viewModel = viewModel)
        }
    }
}

// ----------------------------------------------------
// SCREEN: USER LOGIN
// ----------------------------------------------------
@Composable
fun LoginScreen(
    viewModel: MeetViewModel,
    onNavigateToRegister: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var guestName by remember { mutableStateOf("") }
    var isSigningAsGuest by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF131416))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 450.dp)
                .testTag("login_card"),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF202124)),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Meet Logo Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(bottom = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VideoCall,
                        contentDescription = "Meet Icon",
                        tint = Color(0xFF34A853),
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Google Meet",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Text(
                    text = if (isSigningAsGuest) "Join Call Instantly" else "Secure Collaboration Workspace",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                // Error handler
                uiState.loginError?.let { err ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF5F2120)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = err,
                            color = Color(0xFFF4D2D2),
                            fontSize = 14.sp,
                            modifier = Modifier.padding(12.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (!isSigningAsGuest) {
                    // Regular Login Input Fields
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email address") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .testTag("login_email"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF1A73E8),
                            unfocusedBorderColor = Color.Gray
                        ),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp)
                            .testTag("login_password"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF1A73E8),
                            unfocusedBorderColor = Color.Gray
                        ),
                        singleLine = true
                    )

                    Button(
                        onClick = { viewModel.login(email, password) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("login_submit"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A73E8)),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Text("Log In", fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    TextButton(onClick = onNavigateToRegister) {
                        Text("Create new account", color = Color(0xFF8AB4F8))
                    }

                    Divider(color = Color.DarkGray, modifier = Modifier.padding(vertical = 12.dp))

                    TextButton(onClick = { isSigningAsGuest = true }) {
                        Text("Join session as Guest", color = Color(0xFF34A853), fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    // Quick guest entry
                    OutlinedTextField(
                        value = guestName,
                        onValueChange = { guestName = it },
                        label = { Text("Enter your display name") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp)
                            .testTag("guest_name_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF34A853),
                            unfocusedBorderColor = Color.Gray
                        ),
                        singleLine = true
                    )

                    Button(
                        onClick = { viewModel.joinAsGuest(guestName) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("guest_submit"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34A853)),
                        shape = RoundedCornerShape(25.dp)
                    ) {
                        Text("Enter Workspace", fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    TextButton(onClick = { isSigningAsGuest = false }) {
                        Text("Back to Member sign-in", color = Color.LightGray)
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------
// SCREEN: USER SIGN UP
// ----------------------------------------------------
@Composable
fun RegisterScreen(
    viewModel: MeetViewModel,
    onNavigateToLogin: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF131416))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 450.dp)
                .testTag("register_card"),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF202124)),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Icon(
                    imageVector = Icons.Filled.AccountCircle,
                    contentDescription = "Register Header Icon",
                    tint = Color(0xFF1A73E8),
                    modifier = Modifier.size(54.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Sign Up",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Text(
                    text = "Register to host secure audio-video syncs",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                // Error feedback
                uiState.registerError?.let { err ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF5F2120)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = err,
                            color = Color(0xFFF4D2D2),
                            fontSize = 14.sp,
                            modifier = Modifier.padding(12.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Success feedback
                if (uiState.registerSuccess) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1C5F2B)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Account created successfully!",
                                color = Color(0xFFD2F4D4),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(onClick = onNavigateToLogin) {
                                Text("Click to Log In now", color = Color.White, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Display Name") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .testTag("reg_name"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF1A73E8),
                        unfocusedBorderColor = Color.Gray
                    ),
                    singleLine = true
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email address") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .testTag("reg_email"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF1A73E8),
                        unfocusedBorderColor = Color.Gray
                    ),
                    singleLine = true
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp)
                        .testTag("reg_pass"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFF1A73E8),
                        unfocusedBorderColor = Color.Gray
                    ),
                    singleLine = true
                )

                Button(
                    onClick = { viewModel.register(email, name, password) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("reg_submit"),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A73E8)),
                    shape = RoundedCornerShape(25.dp)
                ) {
                    Text("Register", fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(16.dp))

                TextButton(onClick = onNavigateToLogin) {
                    Text("Already registered? Log in", color = Color(0xFF8AB4F8))
                }
            }
        }
    }
}

// ----------------------------------------------------
// SCREEN: MAIN HOME/DASHBOARD
// ----------------------------------------------------
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(viewModel: MeetViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var inputCode by remember { mutableStateOf("") }
    var activeTab by remember { mutableStateOf(0) } // 0: Connect, 1: Call Log History, 2: WebRTC Spec Dev Console
    val context = LocalContext.current

    val meetingHistoryList = uiState.meetingHistory

    Scaffold(
        topBar = {
            Box(
                modifier = Modifier
                    .background(Color(0xFF202124))
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.VideoCall,
                            contentDescription = "Meet Logo",
                            tint = Color(0xFF34A853),
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Meet Video",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    // Logged-In User Badge Group
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val senderLabel = uiState.currentUser?.displayName ?: uiState.guestName ?: "Guest"
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF3949AB)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = senderLabel.take(1).uppercase(),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        IconButton(
                            onClick = { viewModel.logout() },
                            modifier = Modifier.size(32.dp).testTag("logout_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ExitToApp,
                                contentDescription = "Log out icon",
                                tint = Color.LightGray
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF131416))
                .padding(paddingValues)
        ) {
            // Horizontal Tab Headers
            TabRow(
                selectedTabIndex = activeTab,
                containerColor = Color(0xFF202124),
                contentColor = Color(0xFF1A73E8)
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Connect") },
                    icon = { Icon(Icons.Filled.VideoCall, null) }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("History") },
                    icon = { Icon(Icons.Filled.History, null) }
                )
                Tab(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    text = { Text("Dev Spec") },
                    icon = { Icon(Icons.Filled.Code, null) }
                )
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    fadeIn() togetherWith fadeOut()
                },
                modifier = Modifier.weight(1f)
            ) { selectedTab ->
                when (selectedTab) {
                    0 -> {
                        // TAB 0: JOIN & CREATE
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            item {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Premium video meetings.\nNow available for free, offline simulation.",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center,
                                    lineHeight = 36.sp
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Generate custom meet codes to start high-fidelity conferences with fully functional local CameraX streams.",
                                    color = Color.LightGray,
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.widthIn(max = 500.dp)
                                )
                            }

                            item {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 500.dp),
                                    colors = CardDefaults.cardColors(containerColor = Color(0xFF202124)),
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        // Option A: Join with Code
                                        Text(
                                            text = "Join an ongoing sync",
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            fontSize = 16.sp
                                        )

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = inputCode,
                                                onValueChange = { inputCode = it },
                                                placeholder = { Text("example: abc-defg-hij") },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("meeting_code_input"),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedTextColor = Color.White,
                                                    unfocusedTextColor = Color.White,
                                                    focusedBorderColor = Color(0xFF1A73E8),
                                                    unfocusedBorderColor = Color.Gray
                                                ),
                                                shape = RoundedCornerShape(8.dp),
                                                singleLine = true
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Button(
                                                onClick = {
                                                    if (inputCode.isNotBlank()) {
                                                        viewModel.joinMeeting(inputCode)
                                                    } else {
                                                        Toast.makeText(context, "Please write a room code", Toast.LENGTH_SHORT).show()
                                                    }
                                                },
                                                modifier = Modifier.height(56.dp).testTag("join_meeting_btn"),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A73E8)),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text("Join", fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        Divider(color = Color.DarkGray, modifier = Modifier.padding(vertical = 4.dp))

                                        // Option B: Instant creation
                                        Button(
                                            onClick = { viewModel.createMeeting() },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("create_meeting_btn"),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34A853)),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Filled.VideoCall, null, tint = Color.White)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Start Instant Meeting", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // TAB 1: HISTORY LOGS
                        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            if (meetingHistoryList.isEmpty()) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.HistoryToggleOff,
                                        contentDescription = "Empty History",
                                        tint = Color.Gray,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "No meeting logs recorded",
                                        color = Color.LightGray,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Your hosted or joined history will appear here.",
                                        color = Color.Gray,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp)
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(meetingHistoryList) { mtg ->
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = Color(0xFF202124)),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(16.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Meet Sync: ${mtg.meetingCode}",
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        fontSize = 16.sp
                                                    )
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = "Duration: ${formatDuration(mtg.durationSeconds)} | Attendees: ${mtg.participantsCount}",
                                                        color = Color(0xFF34A853),
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Medium
                                                    )

                                                    if (mtg.hasRecording) {
                                                        Spacer(modifier = Modifier.height(6.dp))
                                                        Card(
                                                            colors = CardDefaults.cardColors(containerColor = Color(0xFF3E1F21)),
                                                            shape = RoundedCornerShape(6.dp),
                                                            modifier = Modifier.clickable {
                                                                val isClient = mtg.recordingMode == "client"
                                                                Toast.makeText(
                                                                    context,
                                                                    "Playing: ${mtg.recordingFilePath}\nMode: " + (if (isClient) "Client Local WebM" else "Server SFU MP4"),
                                                                    Toast.LENGTH_LONG
                                                                ).show()
                                                            }
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = Icons.Filled.Videocam,
                                                                    contentDescription = "Saved Recording icon",
                                                                    tint = Color(0xFFE8716D),
                                                                    modifier = Modifier.size(12.dp)
                                                                )
                                                                Text(
                                                                    text = "Recording Available (${mtg.recordingMode?.uppercase()})",
                                                                    color = Color(0xFFE8716D),
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.Bold
                                                                )
                                                            }
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Text(
                                                        text = timeFormat.format(Date(mtg.startTime)),
                                                        color = Color.Gray,
                                                        fontSize = 11.sp
                                                    )
                                                }

                                                IconButton(
                                                    onClick = {
                                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        val clip = ClipData.newPlainText("Meet Code", mtg.meetingCode)
                                                        clipboard.setPrimaryClip(clip)
                                                        Toast.makeText(context, "Code Copied!", Toast.LENGTH_SHORT).show()
                                                    },
                                                    modifier = Modifier.size(40.dp)
                                                ) {
                                                    Icon(Icons.Filled.ContentCopy, "Copy code", tint = Color.LightGray)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // TAB 2: SYSTEM ARCHITECTURE & CODE SNIPPETS
                        DevCodeConsole(context)
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------
// UI WIDGET: DEV SPEC VIEW
// ----------------------------------------------------
@Composable
fun DevCodeConsole(context: Context) {
    var subTab by remember { mutableStateOf(0) } // 0: Architecture, 1: Node.io Backend, 2: React NextJS Client, 3: Client Rec (Web), 4: Server Rec (SFU)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("Architecture Flow", "Node.js Signaling", "Next.js WebRTC", "Client-Side Rec", "Server-Side Rec SC").forEachIndexed { index, title ->
                Button(
                    onClick = { subTab = index },
                    modifier = Modifier.height(38.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (subTab == index) Color(0xFF1A73E8) else Color(0xFF2D2E30)
                    ),
                    shape = RoundedCornerShape(19.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Text(title, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .background(Color(0xFF202124), shape = RoundedCornerShape(12.dp))
                .padding(14.dp)
        ) {
            val contentString = when (subTab) {
                0 -> ReferenceCode.SYSTEM_ARCHITECTURE_DESC
                1 -> ReferenceCode.BACKEND_CODE_JS
                2 -> ReferenceCode.FRONTEND_CODE_JS
                3 -> ReferenceCode.CLIENT_SIDE_RECORDING_JS
                4 -> ReferenceCode.SERVER_SIDE_RECORDING_DESC + "\n\n" + ReferenceCode.SERVER_SIDE_RECORDING_JS
                else -> ""
            }

            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (subTab == 0 || subTab == 4 && !contentString.startsWith("//")) "System Design Overview" else "Source Code Blueprint",
                        color = Color.LightGray,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )

                    IconButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("Meet Source", contentString)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "Copied reference doc!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, "Copy source", tint = Color(0xFF34A853))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyColumn(modifier = Modifier.fillMaxSize().weight(1f)) {
                    item {
                        Text(
                            text = contentString,
                            fontFamily = FontFamily.Monospace,
                            color = Color(0xFFDCDCDC),
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------
// SCREEN: GENERAL ACTIVE MEETING ROOM (cinematic visual theme)
// ----------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingRoomScreen(viewModel: MeetViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var inputTextMessage by remember { mutableStateOf("") }
    val chatListState = rememberLazyListState()

    // Screen Sharing whiteboard sketch line paths state
    val linePaths = remember { mutableStateListOf<Path>() }
    var currentPath = remember { Path() }

    // Request permissions for camera and sound
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        // log or react to results
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                android.Manifest.permission.CAMERA,
                android.Manifest.permission.RECORD_AUDIO
            )
        )
    }

    // Scroll to latest message on join or new messages
    LaunchedEffect(uiState.chatMessages.size) {
        if (uiState.chatMessages.isNotEmpty()) {
            chatListState.animateScrollToItem(uiState.chatMessages.size - 1)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF131416))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Meeting top title bar
            Box(
                modifier = Modifier
                    .background(Color(0xFF202124))
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "UZER MEET Real-time",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 14.sp
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Code: ${uiState.currentMeetingCode}",
                                color = Color.Gray,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy code icon",
                                tint = Color.LightGray,
                                modifier = Modifier
                                    .size(12.dp)
                                    .clickable {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        val clip = ClipData.newPlainText("Meet Code", uiState.currentMeetingCode ?: "")
                                        clipboard.setPrimaryClip(clip)
                                        Toast.makeText(context, "Meeting code copied!", Toast.LENGTH_SHORT).show()
                                    }
                            )
                        }
                    }

                    // Recording controller pill + attendee metric card
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = if (uiState.isRecording) Color(0xFF3C1816) else Color(0xFF2A2B2D)
                            ),
                            shape = RoundedCornerShape(8.dp),
                            border = if (uiState.isRecording) BorderStroke(1.dp, Color(0xFFF28B82)) else null
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (uiState.isRecording) {
                                    var dotVisible by remember { mutableStateOf(true) }
                                    LaunchedEffect(Unit) {
                                        while (true) {
                                            kotlinx.coroutines.delay(800)
                                            dotVisible = !dotVisible
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(
                                                color = if (dotVisible) Color.Red else Color.Transparent,
                                                shape = CircleShape
                                            )
                                    )
                                    val minutes = uiState.recordingDurationSeconds / 60
                                    val seconds = uiState.recordingDurationSeconds % 60
                                    Text(
                                        text = String.format("REC %02d:%02d", minutes, seconds),
                                        color = Color(0xFFF28B82),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "[${uiState.recordingMode.uppercase()}]",
                                        color = Color.LightGray,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Light
                                    )
                                    IconButton(
                                        onClick = { viewModel.stopRecording() },
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Stop,
                                            contentDescription = "Stop Recording",
                                            tint = Color(0xFFF28B82),
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            val nextMode = if (uiState.recordingMode == "client") "server" else "client"
                                            viewModel.setRecordingMode(nextMode)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3C4043)),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.height(24.dp)
                                    ) {
                                        Text(
                                            text = if (uiState.recordingMode == "client") "Client" else "Server",
                                            fontSize = 9.sp,
                                            color = Color.White
                                        )
                                    }

                                    Button(
                                        onClick = { viewModel.startRecording() },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A73E8)),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        modifier = Modifier.height(24.dp).testTag("start_recording_btn")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .background(Color.Red, shape = CircleShape)
                                            )
                                            Text("Rec", fontSize = 9.sp, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }

                        // Attendees metric
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF2D2E30)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.Filled.People, null, tint = Color(0xFF34A853), modifier = Modifier.size(14.dp))
                                Text(
                                    text = "${uiState.participants.size}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }

            // Central Video grid panel layout
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                // Determine layout depending on screen sharing state
                val isScreenActive = uiState.participants.any { it.isScreenSharing }
                
                if (isScreenActive) {
                    // Screen Share primary spotlight container
                    val sharer = uiState.participants.first { it.isScreenSharing }
                    
                    Column(modifier = Modifier.fillMaxSize()) {
                        Card(
                            modifier = Modifier
                                .weight(1.7f)
                                .fillMaxWidth()
                                .padding(4.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF0F0F10)),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                if (sharer.isLocal) {
                                    // Interactive Collaborative Drawing Board
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFF2D3033))
                                                .padding(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    "Collaborative Whiteboard (Local Share)",
                                                    color = Color.White,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Button(
                                                    onClick = { linePaths.clear() },
                                                    colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                                                    modifier = Modifier.height(24.dp).padding(0.dp),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text("Clear Board", fontSize = 9.sp, color = Color.LightGray)
                                                }
                                            }
                                        }

                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .weight(1f)
                                                .pointerInput(Unit) {
                                                    detectDragGestures(
                                                        onDragStart = { offset ->
                                                            currentPath = Path().apply { moveTo(offset.x, offset.y) }
                                                            linePaths.add(currentPath)
                                                        },
                                                        onDrag = { change, dragAmount ->
                                                            val currentPosition = change.position
                                                            currentPath.lineTo(currentPosition.x, currentPosition.y)
                                                            // Force recomposition
                                                            val index = linePaths.indexOf(currentPath)
                                                            if (index >= 0) {
                                                                linePaths[index] = Path().apply { addPath(currentPath) }
                                                            }
                                                        }
                                                    )
                                                }
                                        ) {
                                            linePaths.forEach { path ->
                                                drawPath(
                                                    path = path,
                                                    color = Color(0xFF34A853),
                                                    style = Stroke(width = 6f, cap = StrokeCap.Round)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    // Simulated Remote Presentation Slide
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1F22)),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(20.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Slideshow,
                                                contentDescription = "Slide Presentation icon",
                                                tint = Color(0xFFF4B400),
                                                modifier = Modifier.size(54.dp)
                                            )
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text(
                                                text = "${sharer.name}'s Presentation",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                            Text(
                                                text = "Project Proposal: WebRTC Cluster Node Scalability",
                                                color = Color.LightGray,
                                                fontSize = 12.sp,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Card(
                                                colors = CardDefaults.cardColors(containerColor = Color(0xFF2B2D31)),
                                                modifier = Modifier.padding(6.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp)) {
                                                    Text("📝 WebRTC Offer/Answer via Signaling Server", fontSize = 11.sp, color = Color.Gray)
                                                    Text("📡 DTLS-SRTP P2P Tunneling", fontSize = 11.sp, color = Color.Gray)
                                                    Text("🔋 STUN Server Connection Status: Connected", fontSize = 11.sp, color = Color(0xFF34A853))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Compact horizontal stream bar at bottom of share
                        Row(
                            modifier = Modifier
                                .weight(0.9f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.participants.forEach { participant ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    ParticipantTile(
                                        participant = participant,
                                        isLocalVideoEnabled = uiState.isLocalVideoEnabled,
                                        avatarColors = viewModel.avatarColors
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Standard visual Grid of attendees (e.g. up to 4 tiles)
                    val count = uiState.participants.size
                    if (count <= 2) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.participants.forEach { participant ->
                                Box(modifier = Modifier.weight(1f)) {
                                    ParticipantTile(
                                        participant = participant,
                                        isLocalVideoEnabled = uiState.isLocalVideoEnabled,
                                        avatarColors = viewModel.avatarColors
                                    )
                                }
                            }
                        }
                    } else {
                        // 2x2 Grid using standard Columns & Rows
                        val pList = uiState.participants
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    pList.getOrNull(0)?.let {
                                        ParticipantTile(it, uiState.isLocalVideoEnabled, viewModel.avatarColors)
                                    }
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    pList.getOrNull(1)?.let {
                                        ParticipantTile(it, uiState.isLocalVideoEnabled, viewModel.avatarColors)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    pList.getOrNull(2)?.let {
                                        ParticipantTile(it, uiState.isLocalVideoEnabled, viewModel.avatarColors)
                                    }
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    pList.getOrNull(3)?.let {
                                        ParticipantTile(it, uiState.isLocalVideoEnabled, viewModel.avatarColors)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Core Controls bar (Google Meet styling)
            Box(
                modifier = Modifier
                    .background(Color(0xFF1A1C1E))
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(vertical = 16.dp, horizontal = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Row wrapping controls with custom spacing
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Microphone Toggle
                        IconButton(
                            onClick = { viewModel.toggleLocalMic() },
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    color = if (uiState.isLocalMicMuted) Color(0xFFF28B82) else Color(0xFF333537),
                                    shape = CircleShape
                               )
                                .testTag("toggle_mic_btn")
                        ) {
                            Icon(
                                imageVector = if (uiState.isLocalMicMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                contentDescription = "Mute Unmute Mic",
                                tint = if (uiState.isLocalMicMuted) Color(0xFF3C0907) else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // 2. Camera Toggle
                        IconButton(
                            onClick = { viewModel.toggleLocalVideo() },
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    color = if (!uiState.isLocalVideoEnabled) Color(0xFFF28B82) else Color(0xFF333537),
                                    shape = CircleShape
                                )
                                .testTag("toggle_video_btn")
                        ) {
                            Icon(
                                imageVector = if (uiState.isLocalVideoEnabled) Icons.Filled.Videocam else Icons.Filled.VideocamOff,
                                contentDescription = "Mute Unmute Cam",
                                tint = if (!uiState.isLocalVideoEnabled) Color(0xFF3C0907) else Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // 3. Screen Share Toggle
                        IconButton(
                            onClick = { viewModel.toggleLocalScreenShare() },
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    color = if (uiState.isLocalScreenSharing) Color(0xFF8AB4F8) else Color(0xFF333537),
                                    shape = CircleShape
                                )
                                .testTag("screen_share_btn")
                        ) {
                            Icon(
                                imageVector = if (uiState.isLocalScreenSharing) Icons.Filled.StopScreenShare else Icons.Filled.ScreenShare,
                                contentDescription = "Screen Sharing",
                                tint = if (uiState.isLocalScreenSharing) Color(0xFF001D35) else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // 4. Hand raise Toggle
                        IconButton(
                            onClick = { viewModel.toggleLocalHandRaise() },
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    color = if (uiState.isLocalHandRaised) Color(0xFFFBBC05) else Color(0xFF333537),
                                    shape = CircleShape
                                )
                                .testTag("hand_raise_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BackHand,
                                contentDescription = "Raise Hand Toggle",
                                tint = if (uiState.isLocalHandRaised) Color.Black else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // 5. In-Meeting Chat Drawer Trigger
                        Box {
                            IconButton(
                                onClick = { viewModel.setChatVisibility(!uiState.isChatVisible) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(
                                        color = if (uiState.isChatVisible) Color(0xFF8AB4F8) else Color(0xFF333537),
                                        shape = CircleShape
                                    )
                                    .testTag("chat_drawer_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Chat,
                                    contentDescription = "Active In Call Chat Launcher",
                                    tint = if (uiState.isChatVisible) Color(0xFF001D35) else Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            
                            // Active notification dot on unread replies 
                            if (uiState.chatMessages.isNotEmpty() && !uiState.isChatVisible) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(Color(0xFF34A853), shape = CircleShape)
                                        .align(Alignment.TopEnd)
                                )
                            }
                        }

                        // 6. User Directory list Trigger
                        IconButton(
                            onClick = { viewModel.setParticipantsListVisibility(!uiState.isParticipantsListVisible) },
                            modifier = Modifier
                                .size(48.dp)
                                .background(
                                    color = if (uiState.isParticipantsListVisible) Color(0xFF8AB4F8) else Color(0xFF333537),
                                    shape = CircleShape
                                )
                                .testTag("participants_drawer_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.People,
                                contentDescription = "Active Call Directory List Launcher",
                                tint = if (uiState.isParticipantsListVisible) Color(0xFF001D35) else Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // 7. Call Disconnect Hang-up (Wide Pill shape)
                        IconButton(
                            onClick = { viewModel.leaveMeeting() },
                            modifier = Modifier
                                .width(64.dp)
                                .height(48.dp)
                                .background(Color(0xFFF28B82), shape = RoundedCornerShape(24.dp))
                                .testTag("hang_up_call_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CallEnd,
                                contentDescription = "Hang Up Room Call",
                                tint = Color(0xFF3C0907),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // SLIDE UP: IN-MEETING CHAT SIDE DRAWER 
        AnimatedVisibility(
            visible = uiState.isChatVisible,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.55f)
                .align(Alignment.BottomCenter)
        ) {
            Card(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1F22)),
                elevation = CardDefaults.cardElevation(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Chat, null, tint = Color(0xFF1A73E8), modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "In-Call Messaging",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 16.sp
                            )
                        }

                        IconButton(
                            onClick = { viewModel.setChatVisibility(false) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Filled.Close, null, tint = Color.LightGray)
                        }
                    }

                    Text(
                        "Messages are visible only to active participants of this sync session.",
                        fontSize = 11.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    // Message list 
                    LazyColumn(
                        state = chatListState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(uiState.chatMessages) { chat ->
                            val isSys = chat.senderName == "System"
                            if (isSys) {
                                Text(
                                    text = chat.messageText,
                                    fontSize = 11.sp,
                                    color = Color.LightGray,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .background(Color(0xFF2B2D31), shape = RoundedCornerShape(8.dp))
                                        .padding(6.dp)
                                )
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = if (chat.isLocal) Alignment.End else Alignment.Start
                                ) {
                                    Text(
                                        text = chat.senderName,
                                        fontSize = 11.sp,
                                        color = Color.Gray,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                    )
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (chat.isLocal) Color(0xFF0B57D0) else Color(0xFF2B2D31)
                                        ),
                                        shape = RoundedCornerShape(
                                            topStart = 16.dp, 
                                            topEnd = 16.dp, 
                                            bottomStart = if (chat.isLocal) 16.dp else 0.dp, 
                                            bottomEnd = if (chat.isLocal) 0.dp else 16.dp
                                        )
                                    ) {
                                        Text(
                                            text = chat.messageText,
                                            color = Color.White,
                                            fontSize = 14.sp,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Input Send footer 
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inputTextMessage,
                            onValueChange = { inputTextMessage = it },
                            placeholder = { Text("Send message to everyone") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("chat_input_text_field"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color(0xFF1A73E8),
                                unfocusedBorderColor = Color.Gray
                            ),
                            shape = RoundedCornerShape(24.dp),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        IconButton(
                            onClick = {
                                if (inputTextMessage.isNotBlank()) {
                                    viewModel.sendChatMessage(inputTextMessage)
                                    inputTextMessage = ""
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color(0xFF1A73E8), shape = CircleShape)
                                .testTag("chat_send_button")
                        ) {
                            Icon(Icons.Filled.Send, "Send", tint = Color.White)
                        }
                    }
                }
            }
        }

        // SLIDE UP: PARTICIPANTS CONTROL LIST DRAWER 
        AnimatedVisibility(
            visible = uiState.isParticipantsListVisible,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.55f)
                .align(Alignment.BottomCenter)
        ) {
            Card(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1F22)),
                elevation = CardDefaults.cardElevation(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.People, null, tint = Color(0xFF34A853), modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Participants Active Directory (${uiState.participants.size})",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 16.sp
                            )
                        }

                        IconButton(
                            onClick = { viewModel.setParticipantsListVisibility(false) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Filled.Close, null, tint = Color.LightGray)
                        }
                    }

                    Text(
                        "Administrate calls. Mute attendees or remove participants below in simulation.",
                        fontSize = 11.sp,
                        color = Color.Gray,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    // Participant roster log list 
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(uiState.participants) { attendee ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF2B2D31)),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(CircleShape)
                                                .background(viewModel.avatarColors[attendee.avatarColorIndex]),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = attendee.name.take(1).uppercase(),
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column {
                                            Text(
                                                text = attendee.name,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = if (attendee.isLocal) "Moderator / Host" else "Invited Participant",
                                                color = Color.Gray,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }

                                    // Controls (Only show action tools for mock remote peers)
                                    if (!attendee.isLocal) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { viewModel.toggleRemoteParticipantMic(attendee.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (attendee.isMicOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                                                    contentDescription = "Toggle remote mic",
                                                    tint = if (attendee.isMicOn) Color.LightGray else Color(0xFFEA4335)
                                                )
                                            }

                                            Spacer(modifier = Modifier.width(4.dp))

                                            IconButton(
                                                onClick = { viewModel.removeParticipant(attendee.id) },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PersonRemove,
                                                    contentDescription = "Kick remote buddy",
                                                    tint = Color(0xFFEA4335)
                                                )
                                            }
                                        }
                                    } else {
                                        Text(
                                            "You",
                                            color = Color(0xFF1A73E8),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(end = 12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.isRecordingSaving) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF282A2D)),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.padding(24.dp).widthIn(max = 320.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(color = Color(0xFF8AB4F8))
                        Text(
                            text = "Processing Video Stream",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            fontSize = 16.sp
                        )
                        Text(
                            text = if (uiState.recordingMode == "client") {
                                "Client WebRTC MediaRecorder is muxing canvas frames and combined audio tracks locally, compiling standard webm packets for local download..."
                            } else {
                                "Server SFU Recorder is intercepting raw RTP packet segments, triggering live FFmpeg transcoders, and writing standard MP4 files directly to Cloud Sync stores..."
                            },
                            fontSize = 12.sp,
                            color = Color.LightGray,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------
// UI REPRESENTATION: ACTIVE VIDEO FEED TILE FOR WORKSPACE
// ----------------------------------------------------
@Composable
fun ParticipantTile(
    participant: Participant,
    isLocalVideoEnabled: Boolean,
    avatarColors: List<Color>,
    modifier: Modifier = Modifier
) {
    val outlineBorderColor = if (participant.activeSpeakerLevel > 0.2f) {
        Color(0xFF8AB4F8) // Sleek light blue speaking highlight
    } else {
        Color.Transparent
    }

    Card(
        modifier = modifier
            .fillMaxSize()
            .padding(4.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF333537)),
        border = if (outlineBorderColor != Color.Transparent) BorderStroke(2.dp, outlineBorderColor) else null
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            if (participant.isLocal) {
                // LOCAL VIDEO FEED WINDOW: CameraX or Avatar 
                if (isLocalVideoEnabled) {
                    CameraPreview(modifier = Modifier.fillMaxSize())
                } else {
                    // Muted placeholder avatar view
                    CardAvatarView(participant.name, avatarColors[participant.avatarColorIndex])
                }
            } else {
                // REMOTE VIDEO VIEW: Simulation or Shared screen projection
                if (participant.isCameraOn) {
                    // Beautiful moving waves mimicking camera activity on simulated client!
                    SimulatedCameraNoise(participant.name, avatarColors[participant.avatarColorIndex])
                } else {
                    // Standard closed video avatar view
                    CardAvatarView(participant.name, avatarColors[participant.avatarColorIndex])
                }
            }

            // In-video status overlays (Sleek backdrop-blur badges)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                // Bottom Left Backdrop-blurred Name & Mic Status Pill
                Box(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.4f), shape = RoundedCornerShape(50))
                        .background(Color.White.copy(alpha = 0.05f), shape = RoundedCornerShape(50))
                        .border(BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)), shape = RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .align(Alignment.BottomStart)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = participant.name,
                            color = Color(0xFFE2E2E6),
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        )
                        Icon(
                            imageVector = if (participant.isMicOn) Icons.Filled.Mic else Icons.Filled.MicOff,
                            contentDescription = "Mic Indicator",
                            tint = if (participant.isMicOn) Color(0xFF8AB4F8) else Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                // Top Right Indicators (Equalizer circle if speaking, hand raise)
                Row(
                    modifier = Modifier.align(Alignment.TopEnd),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (participant.activeSpeakerLevel > 0.2f) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(Color(0xFF8AB4F8), shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Equalizer,
                                contentDescription = "Speaking indicator",
                                tint = Color(0xFF001D35),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    if (participant.isHandRaised) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .background(Color(0xFFFBBC05), shape = CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BackHand,
                                contentDescription = "Hand Raised indicator",
                                tint = Color.Black,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// Contrast Text Color resolver helper
fun getContrastTextColor(color: Color): Color {
    return if (color == Color(0xFFA8C7FA)) {
        Color(0xFF062E6F)
    } else if (color == Color(0xFFC2E7FF)) {
        Color(0xFF001D35)
    } else if (color == Color(0xFFC4EED0)) {
        Color(0xFF072711)
    } else if (color == Color(0xFFFDD0C7)) {
        Color(0xFF410002)
    } else if (color == Color(0xFFE8DDFF)) {
        Color(0xFF21005D)
    } else if (color == Color(0xFFFFE082)) {
        Color(0xFF3E2723)
    } else if (color == Color(0xFFFFB5B5)) {
        Color(0xFF4A0002)
    } else {
        Color.White
    }
}

// Placeholder Avatar view
@Composable
fun CardAvatarView(name: String, color: Color) {
    val initials = name.split("\\s+".toRegex())
        .mapNotNull { it.firstOrNull() }
        .take(2)
        .joinToString("")
        .uppercase()
    val displayText = if (initials.isNotEmpty()) initials else name.take(1).uppercase()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF333537)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .background(color, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = displayText,
                color = getContrastTextColor(color),
                fontWeight = FontWeight.SemiBold,
                fontSize = 32.sp
            )
        }
    }
}

// Simulated active peer camera visuals
@Composable
fun SimulatedCameraNoise(name: String, color: Color) {
    val initials = name.split("\\s+".toRegex())
        .mapNotNull { it.firstOrNull() }
        .take(2)
        .joinToString("")
        .uppercase()
    val displayText = if (initials.isNotEmpty()) initials else name.take(1).uppercase()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF2D2E30)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .background(color, shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayText,
                    color = getContrastTextColor(color),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 32.sp
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(Color(0xFF8AB4F8), shape = CircleShape)
                )
                Text(
                    text = "Live Stream active",
                    color = Color(0xFFC4C7C5),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Light
                )
            }
        }
    }
}

// Helpers
private fun formatDuration(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", m, s)
}
