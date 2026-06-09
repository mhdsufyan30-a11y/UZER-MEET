package com.example

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DatabaseProvider
import com.example.data.Meeting
import com.example.data.User
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.random.Random

// In-meeting chat message
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val senderName: String,
    val isLocal: Boolean,
    val messageText: String,
    val timestamp: Long = System.currentTimeMillis()
)

// Active Call Participant
data class Participant(
    val id: String,
    val name: String,
    val isMicOn: Boolean,
    val isCameraOn: Boolean,
    val isLocal: Boolean = false,
    val isScreenSharing: Boolean = false,
    val isHandRaised: Boolean = false,
    val avatarColorIndex: Int = 0,
    val activeSpeakerLevel: Float = 0f
)

// UI State Bundle
data class MeetUiState(
    val currentUser: User? = null,
    val isGuest: Boolean = false,
    val guestName: String? = null,
    val loginError: String? = null,
    val registerError: String? = null,
    val registerSuccess: Boolean = false,
    
    // Core Navigation & Lobby states
    val currentMeetingCode: String? = null,
    val isInMeeting: Boolean = false,
    val meetingHistory: List<Meeting> = emptyList(),
    
    // Live Conferencing variables
    val isLocalMicMuted: Boolean = false,
    val isLocalVideoEnabled: Boolean = true,
    val isLocalScreenSharing: Boolean = false,
    val isLocalHandRaised: Boolean = false,
    val participants: List<Participant> = emptyList(),
    val chatMessages: List<ChatMessage> = emptyList(),
    val isChatVisible: Boolean = false,
    val isParticipantsListVisible: Boolean = false,
    
    // Recording features state
    val isRecording: Boolean = false,
    val recordingMode: String = "client", // "client" or "server"
    val recordingDurationSeconds: Int = 0,
    val isRecordingSaving: Boolean = false,
    val recordingError: String? = null
)

class MeetViewModel(application: Application) : AndroidViewModel(application) {
    private val db = DatabaseProvider.getDatabase(application)
    private val userDao = db.userDao()
    private val meetingDao = db.meetingDao()

    private val _uiState = MutableStateFlow(MeetUiState())
    val uiState: StateFlow<MeetUiState> = _uiState.asStateFlow()

    private var simulationJob: Job? = null
    private var durationJob: Job? = null
    private var recordingTimerJob: Job? = null
    private var activeMeetingDuration: Int = 0

    // List of colorful avatar background colors (Sleek Interface pastel palette)
    val avatarColors = listOf(
        Color(0xFFA8C7FA), // Light Blue
        Color(0xFFC2E7FF), // Sky Blue
        Color(0xFFC4EED0), // Sage Green
        Color(0xFFFDD0C7), // Sand Peach
        Color(0xFFE8DDFF), // Soft Lavender
        Color(0xFFFFE082), // Pale Lemon
        Color(0xFFFFB5B5)  // Muted Rose
    )

    init {
        // Collect meeting history from database
        viewModelScope.launch {
            meetingDao.getAllMeetings().collect { history ->
                _uiState.update { it.copy(meetingHistory = history) }
            }
        }
    }

    // Register simple user
    fun register(email: String, name: String, pass: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(registerError = null, registerSuccess = false) }
            if (email.isBlank() || name.isBlank() || pass.isBlank()) {
                _uiState.update { it.copy(registerError = "All fields are required") }
                return@launch
            }
            try {
                val existing = userDao.getUserByEmail(email)
                if (existing != null) {
                    _uiState.update { it.copy(registerError = "User with this email already exists") }
                    return@launch
                }
                val newUser = User(email = email, passwordHash = pass, displayName = name)
                userDao.insertUser(newUser)
                _uiState.update { it.copy(registerSuccess = true) }
            } catch (e: Exception) {
                _uiState.update { it.copy(registerError = "Registration failed: ${e.localizedMessage}") }
            }
        }
    }

    // Login simple user
    fun login(email: String, pass: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(loginError = null) }
            if (email.isBlank() || pass.isBlank()) {
                _uiState.update { it.copy(loginError = "Emil and Password required") }
                return@launch
            }
            try {
                val user = userDao.getUserByEmail(email)
                if (user == null || user.passwordHash != pass) {
                    _uiState.update { it.copy(loginError = "Invalid email or password") }
                    return@launch
                }
                _uiState.update { it.copy(currentUser = user, isGuest = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(loginError = "Login failed: ${e.localizedMessage}") }
            }
        }
    }

    // Join as Guest
    fun joinAsGuest(name: String) {
        if (name.isBlank()) {
            _uiState.update { it.copy(loginError = "Name cannot be empty") }
            return
        }
        _uiState.update { 
            it.copy(
                currentUser = null,
                isGuest = true,
                guestName = name,
                loginError = null
            ) 
        }
    }

    // Sign out / Log out
    fun logout() {
        _uiState.update { 
            it.copy(
                currentUser = null, 
                isGuest = false, 
                guestName = null,
                registerSuccess = false
            ) 
        }
    }

    // Generate Meet Format Code (e.g. wxy-zabc-def)
    fun generateMeetingCode(): String {
        val chars = "abcdefghijklmnopqrstuvwxyz"
        val r = Random(System.nanoTime())
        val p1 = (1..3).map { chars[r.nextInt(chars.length)] }.joinToString("")
        val p2 = (1..4).map { chars[r.nextInt(chars.length)] }.joinToString("")
        val p3 = (1..3).map { chars[r.nextInt(chars.length)] }.joinToString("")
        return "$p1-$p2-$p3"
    }

    // Create Call & Join directly
    fun createMeeting() {
        val code = generateMeetingCode()
        joinMeeting(code)
    }

    // Join room with code
    fun joinMeeting(code: String) {
        val sanitized = code.trim().lowercase()
        if (sanitized.isEmpty()) return

        // Set up local user name
        val localUserName = _uiState.value.currentUser?.displayName 
            ?: _uiState.value.guestName 
            ?: "Guest User"

        // Initialize Call states
        val localParticipant = Participant(
            id = "local_user",
            name = "$localUserName (You)",
            isMicOn = !_uiState.value.isLocalMicMuted,
            isCameraOn = _uiState.value.isLocalVideoEnabled,
            isLocal = true,
            avatarColorIndex = 0
        )

        // Initialize simulated peers (Google Meet buddies)
        val buddy1 = Participant(
            id = "buddy_1",
            name = "Sarah Jenkins",
            isMicOn = true,
            isCameraOn = true,
            avatarColorIndex = 1
        )
        val buddy2 = Participant(
            id = "buddy_2",
            name = "Alex Rivera",
            isMicOn = false,
            isCameraOn = true,
            avatarColorIndex = 2
        )
        val buddy3 = Participant(
            id = "buddy_3",
            name = "David Chen",
            isMicOn = true,
            isCameraOn = false,
            avatarColorIndex = 4
        )

        _uiState.update {
            it.copy(
                currentMeetingCode = sanitized,
                isInMeeting = true,
                isLocalMicMuted = false,
                isLocalVideoEnabled = true,
                isLocalScreenSharing = false,
                isLocalHandRaised = false,
                chatMessages = listOf(
                    ChatMessage(
                        senderName = "System",
                        isLocal = false,
                        messageText = "You joined the meeting ($sanitized). Share the code with others to collaborate."
                    )
                ),
                participants = listOf(localParticipant, buddy1, buddy2, buddy3),
                isChatVisible = false,
                isParticipantsListVisible = false
            )
        }

        // Reset meeting duration tracker
        activeMeetingDuration = 0
        startDurationTracker()

        // Start active attendee behavior simulation 
        startParticipantSimulation()
    }

    // Toggle Local Microphone
    fun toggleLocalMic() {
        _uiState.update { state ->
            val updatedMute = !state.isLocalMicMuted
            val updatedList = state.participants.map {
                if (it.isLocal) it.copy(isMicOn = !updatedMute) else it
            }
            state.copy(
                isLocalMicMuted = updatedMute,
                participants = updatedList
            )
        }
    }

    // Toggle Local Camera
    fun toggleLocalVideo() {
        _uiState.update { state ->
            val updatedVideo = !state.isLocalVideoEnabled
            val updatedList = state.participants.map {
                if (it.isLocal) it.copy(isCameraOn = updatedVideo) else it
            }
            state.copy(
                isLocalVideoEnabled = updatedVideo,
                participants = updatedList
            )
        }
    }

    // Toggle Screen Share
    fun toggleLocalScreenShare() {
        _uiState.update { state ->
            val updatedSharing = !state.isLocalScreenSharing
            
            // If we start sharing, toggle other remote sharings off 
            val updatedList = state.participants.map {
                if (it.isLocal) {
                    it.copy(isScreenSharing = updatedSharing, isCameraOn = if (updatedSharing) false else state.isLocalVideoEnabled)
                } else {
                    it.copy(isScreenSharing = false) // other participants stop if local starts
                }
            }
            state.copy(
                isLocalScreenSharing = updatedSharing,
                isLocalVideoEnabled = if (updatedSharing) false else state.isLocalVideoEnabled,
                participants = updatedList
            )
        }
        
        // Post notification in Chat
        val statusMsg = if (_uiState.value.isLocalScreenSharing) "started sharing their screen" else "stopped sharing their screen"
        val user = _uiState.value.currentUser?.displayName ?: _uiState.value.guestName ?: "Guest"
        addSystemMessage("$user $statusMsg.")
    }

    // Raise / Lower Hand
    fun toggleLocalHandRaise() {
        _uiState.update { state ->
            val updatedHand = !state.isLocalHandRaised
            val updatedList = state.participants.map {
                if (it.isLocal) it.copy(isHandRaised = updatedHand) else it
            }
            state.copy(
                isLocalHandRaised = updatedHand,
                participants = updatedList
            )
        }
    }

    // Open/Close chat drawer
    fun setChatVisibility(visible: Boolean) {
        _uiState.update { it.copy(isChatVisible = visible, isParticipantsListVisible = if (visible) false else it.isParticipantsListVisible) }
    }

    // Open/Close participants custom panel
    fun setParticipantsListVisibility(visible: Boolean) {
        _uiState.update { it.copy(isParticipantsListVisible = visible, isChatVisible = if (visible) false else it.isChatVisible) }
    }

    // Send user message
    fun sendChatMessage(text: String) {
        if (text.isBlank()) return
        val localUserName = _uiState.value.currentUser?.displayName 
            ?: _uiState.value.guestName 
            ?: "Guest User"

        val msg = ChatMessage(senderName = localUserName, isLocal = true, messageText = text)
        _uiState.update { it.copy(chatMessages = it.chatMessages + msg) }

        // Trigger smart response script simulation
        triggerSimulatedResponse(text)
    }

    // Kick/Mute remote participant (Moderator tools simulation)
    fun toggleRemoteParticipantMic(id: String) {
        _uiState.update { state ->
            val list = state.participants.map {
                if (it.id == id) it.copy(isMicOn = !it.isMicOn) else it
            }
            state.copy(participants = list)
        }
    }

    fun removeParticipant(id: String) {
        val currentPart = _uiState.value.participants.find { it.id == id }
        if (currentPart != null) {
            _uiState.update { state ->
                state.copy(participants = state.participants.filter { it.id != id })
            }
            addSystemMessage("${currentPart.name} was removed from the meeting.")
        }
    }

    // End/Leave Meeting loop
    fun leaveMeeting() {
        val code = _uiState.value.currentMeetingCode ?: "abc-defg-hij"
        val participantsCount = _uiState.value.participants.size
        val wasRecording = _uiState.value.isRecording
        val recordingModeValue = _uiState.value.recordingMode

        // Stop updates
        simulationJob?.cancel()
        durationJob?.cancel()
        recordingTimerJob?.cancel()

        // Persist records into Room
        viewModelScope.launch {
            try {
                val fileName = if (wasRecording) {
                    if (recordingModeValue == "client") {
                        "UZER_RECO_CLIENT_LOCAL_${System.currentTimeMillis() % 100000}.mp4"
                    } else {
                        "UZER_RECO_SERVER_SFU_REMOTE_${System.currentTimeMillis() % 100000}.mp4"
                    }
                } else {
                    null
                }

                val mtg = Meeting(
                    meetingCode = code,
                    title = "Group Project sync",
                    durationSeconds = activeMeetingDuration,
                    participantsCount = participantsCount,
                    hasRecording = wasRecording,
                    recordingFilePath = fileName,
                    recordingMode = if (wasRecording) recordingModeValue else null
                )
                meetingDao.insertMeeting(mtg)
            } catch (e: Exception) {
                // local persist fails safely
            }
            
            _uiState.update {
                it.copy(
                    currentMeetingCode = null,
                    isInMeeting = false,
                    isChatVisible = false,
                    isParticipantsListVisible = false,
                    isRecording = false,
                    recordingDurationSeconds = 0,
                    chatMessages = emptyList(),
                    participants = emptyList()
                )
            }
        }
    }

    // Set active recording strategy: "client" or "server"
    fun setRecordingMode(mode: String) {
        _uiState.update { it.copy(recordingMode = mode) }
    }

    // Start Recording the ongoing session
    fun startRecording() {
        val mode = _uiState.value.recordingMode
        val isClientMode = mode == "client"
        
        _uiState.update {
            it.copy(
                isRecording = true,
                recordingDurationSeconds = 0,
                recordingError = null
            )
        }

        val modeDesc = if (isClientMode) {
            "Client-Side mode (using HTML5 Canvas & Web Audio on navigator.mediaDevices)"
        } else {
            "Server-Side SFU pipeline mode (using Mediasoup & FFmpeg RTMP integration)"
        }
        
        addSystemMessage("Recording started: Running in $modeDesc.")

        recordingTimerJob?.cancel()
        recordingTimerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _uiState.update { it.copy(recordingDurationSeconds = it.recordingDurationSeconds + 1) }
            }
        }
    }

    // Stop and save ongoing session recording
    fun stopRecording() {
        if (!_uiState.value.isRecording) return
        val recordDuration = _uiState.value.recordingDurationSeconds
        val mode = _uiState.value.recordingMode

        recordingTimerJob?.cancel()
        _uiState.update { it.copy(isRecordingSaving = true) }

        viewModelScope.launch {
            // Simulate compression and export processing time
            delay(1500)

            val fileLabel = if (mode == "client") {
                "UZER_RECO_CLIENT_LOCAL_${System.currentTimeMillis() % 100000}.mp4"
            } else {
                "UZER_RECO_SERVER_SFU_REMOTE_${System.currentTimeMillis() % 100000}.mp4"
            }

            _uiState.update {
                it.copy(
                    isRecording = false,
                    isRecordingSaving = false,
                    recordingDurationSeconds = 0
                )
            }

            addSystemMessage("Recording successfully captured and archived! Total duration: $recordDuration seconds. File reference: $fileLabel.")
        }
    }

    // Internals: Duration tracking
    private fun startDurationTracker() {
        durationJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                activeMeetingDuration += 1
            }
        }
    }

    // Internals: Adds System Message
    private fun addSystemMessage(text: String) {
        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + ChatMessage(
                    senderName = "System",
                    isLocal = false,
                    messageText = text
                )
            )
        }
    }

    // Simulates speaking activity level changes periodically to make meeting visual grid reactive!
    private fun startParticipantSimulation() {
        simulationJob = viewModelScope.launch {
            val rand = Random(System.nanoTime())
            while (true) {
                delay(1800)
                _uiState.update { state ->
                    val updatedParticipants = state.participants.map { participant ->
                        if (participant.isLocal) {
                            // If local mic is on, occasionally draw voice levels
                            val lvl = if (!state.isLocalMicMuted && rand.nextBoolean()) rand.nextFloat() * 0.9f else 0f
                            participant.copy(activeSpeakerLevel = lvl)
                        } else {
                            // Remote mic controls level
                            val isSpeaking = participant.isMicOn && (rand.nextInt(10) < 4) // 40% chance of speaking if unmuted
                            val level = if (isSpeaking) rand.nextFloat() * 0.85f + 0.15f else 0f
                            
                            // 5% chance of remote participant toggling cam or mic for reality
                            var updatedMic = participant.isMicOn
                            var updatedCam = participant.isCameraOn
                            if (rand.nextInt(100) < 5) {
                                updatedMic = !updatedMic
                            }
                            if (rand.nextInt(100) < 3 && !participant.isScreenSharing) {
                                updatedCam = !updatedCam
                            }
                            
                            participant.copy(
                                activeSpeakerLevel = level,
                                isMicOn = updatedMic,
                                isCameraOn = updatedCam
                            )
                        }
                    }
                    
                    // Occasionally make participants write status messages or raise hand
                    if (rand.nextInt(100) < 6) {
                        val buddyIndex = rand.nextInt(1, state.participants.size.coerceAtLeast(2))
                        val buddy = state.participants.getOrNull(buddyIndex)
                        if (buddy != null && !buddy.isLocal) {
                            // toggle hand raise
                            val list = updatedParticipants.map {
                                if (it.id == buddy.id) it.copy(isHandRaised = !it.isHandRaised) else it
                            }
                            state.copy(participants = list)
                        } else {
                            state.copy(participants = updatedParticipants)
                        }
                    } else {
                        state.copy(participants = updatedParticipants)
                    }
                }
            }
        }
    }

    // Smart interactive responsive chat bot scripts
    private fun triggerSimulatedResponse(userText: String) {
        val cleanText = userText.trim().lowercase()
        viewModelScope.launch {
            // Wait 1 to 2.5 seconds to mimic typical real person typing
            delay(Random.nextLong(1200, 2600))
            
            val state = _uiState.value
            if (!state.isInMeeting || state.participants.size <= 1) return@launch
            
            // Choose a remote responder
            val buddies = state.participants.filter { !it.isLocal }
            if (buddies.isEmpty()) return@launch
            val responder = buddies[Random.nextInt(buddies.size)]
            
            val replyText = when {
                cleanText.contains("hello") || cleanText.contains("hi") -> {
                    listOf(
                        "Hey! Glad you could join our sync.",
                        "Hello! How's the day going?",
                        "Hi there! Let's get started whenever you're ready."
                    ).random()
                }
                cleanText.contains("agora") || cleanText.contains("webrtc") || cleanText.contains("video") || cleanText.contains("audio") -> {
                    listOf(
                        "Yes! The WebRTC peer offer-answer connection looks solid or we can scale with Agora SDK.",
                        "We can definitely integrate Agora or Daily.co on production for high scalability.",
                        "Audio is perfectly clear on my end! The low-latency stream is running fluidly."
                    ).random()
                }
                cleanText.contains("screen") || cleanText.contains("share") || cleanText.contains("slide") || cleanText.contains("present") -> {
                    listOf(
                        "Your screen looks perfectly clear! I see the architecture block diagram.",
                        "I can share my wireframe mockup document if you'd like.",
                        "Looks neat! Let me write these action items in the meeting notes."
                    ).random()
                }
                cleanText.contains("code") || cleanText.contains("link") || cleanText.contains("join") -> {
                    listOf(
                        "Yes, the random Room ID works perfectly. I shared the code on our channel.",
                        "Anyone can join using this 10-char link code directly.",
                        "Should we record this session for our engineering archives?"
                    ).random()
                }
                cleanText.contains("bye") || cleanText.contains("leave") || cleanText.contains("disconnect") -> {
                    listOf(
                        "Goodbye! Talk to you next time.",
                        "Catch you later, sync up on Slack!",
                        "Thanks for the sync, have a great evening!"
                    ).random()
                }
                else -> {
                    listOf(
                        "That details perfectly with what we had planned.",
                        "Interesting point, let's explore that design route.",
                        "I added that to our project milestones. Shall we review the next slide?",
                        "Agreed! Let's ensure the backend signaling server handles the WebRTC offers safely."
                    ).random()
                }
            }
            
            val replyMsg = ChatMessage(
                senderName = responder.name,
                isLocal = false,
                messageText = replyText
            )
            
            _uiState.update {
                it.copy(chatMessages = it.chatMessages + replyMsg)
            }
        }
    }
}
