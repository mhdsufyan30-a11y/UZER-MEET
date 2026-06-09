package com.example.ui

object ReferenceCode {
    val SYSTEM_ARCHITECTURE_DESC = """## Signaling Handshake Scheme
A standard Google Meet-like conferencing architecture comprises three main tiers:

1. **Frontend Client (Next.js/React)**: Operates inside the browser to access AV devices via navigator.mediaDevices.getUserMedia(). It creates a local RTCPeerConnection and negotiates stream parameters.

2. **Signaling Server (Socket.io/Node.js)**: Acts as an intermediary routing agent. Peers do not know each other's network addresses at startup. The signaling server relays SDP (Session Description Protocol) offers, answers, and ICE candidates between participants in specific calling rooms.

3. **STUN/TURN NAT Traversal**: Facilitates NAT communication. STUN servers discover external public IPs. If direct Peer-to-Peer streaming is blocked by tight firewalls, TURN servers relay all live audiovisual packets safely.

4. **Media Servers (SFU)**: For group visual layouts (3+ peers), direct mesh WebRTC becomes heavy on user upload bandwidth. A Selective Forwarding Unit (SFU) media server routes video streams efficiently, saving cellular network charges.
"""

    val BACKEND_CODE_JS = """// ==========================================
// BACKEND: SERVER.JS (Express + Socket.io WebRTC Signaling)
// ==========================================
const express = require('express');
const http = require('http');
const { Server } = require('socket.io');

const app = express();
const server = http.createServer(app);
const io = new Server(server, {
  cors: { origin: '*', methods: ['GET', 'POST'] }
});

// Cache map of active users grouped by room codes
const rooms = {}; 

io.on('connection', (socket) => {
  console.log('Socket client connected:', socket.id);

  // 1. Participant Joins Room
  socket.on('join-room', ({ roomCode, userName }) => {
    socket.join(roomCode);
    
    if (!rooms[roomCode]) {
      rooms[roomCode] = [];
    }
    
    // Cache occupant metadata
    rooms[roomCode].push({ id: socket.id, userName });
    console.log('User ' + userName + ' joined room ' + roomCode);

    // Notify other peers already present in the room
    const otherUsers = rooms[roomCode].filter(user => user.id !== socket.id);
    socket.emit('all-users-in-room', otherUsers);
  });

  // 2. Relay SDP WebRTC Offer (Initiated by Joiner)
  socket.on('send-webrtc-offer', ({ targetUserId, sdpOffer, senderName }) => {
    io.to(targetUserId).emit('webrtc-offer-received', {
      senderId: socket.id,
      sdpOffer,
      senderName
    });
  });

  // 3. Relay SDP WebRTC Answer (Response from Peer)
  socket.on('send-webrtc-answer', ({ targetUserId, sdpAnswer }) => {
    io.to(targetUserId).emit('webrtc-answer-received', {
      senderId: socket.id,
      sdpAnswer
    });
  });

  // 4. Exchanging ICE Network Candidates
  socket.on('send-ice-candidate', ({ targetUserId, candidate }) => {
    io.to(targetUserId).emit('ice-candidate-received', {
      senderId: socket.id,
      candidate
    });
  });

  // 5. Handling Disconnection
  socket.on('disconnect', () => {
    console.log('Client leaving:', socket.id);
    for (const roomCode of Object.keys(rooms)) {
      rooms[roomCode] = rooms[roomCode].filter(user => user.id !== socket.id);
      if (rooms[roomCode].length === 0) {
        delete rooms[roomCode];
      } else {
        // Broadcast leaving event to other occupants
        socket.to(roomCode).emit('user-left-room', socket.id);
      }
    }
  });
});

const PORT = process.env.PORT || 5000;
server.listen(PORT, () => {
  console.log('Signaling server running on port ' + PORT);
});"""

    val FRONTEND_CODE_JS = """// ==========================================
// FRONTEND: MEETINGROOM.TSX (Next.js/React & Simple-Peer Integration)
// ==========================================
import { useEffect, useRef, useState } from 'react';
import io from 'socket.io-client';
import Peer from 'simple-peer';

interface PeerStream {
  peerId: string;
  peerName: string;
  peerObject: Peer.Instance;
}

export default function MeetingRoom({ roomCode, userName }) {
  const [localStream, setLocalStream] = useState<MediaStream | null>(null);
  const [remoteStreams, setRemoteStreams] = useState<Array<{ peerId: string; name: string; stream: MediaStream }>>([]);
  const [micActive, setMicActive] = useState(true);
  const [videoActive, setVideoActive] = useState(true);

  const socketRef = useRef<any>(null);
  const localVideoRef = useRef<HTMLVideoElement>(null);
  const peersRef = useRef<PeerStream[]>([]);

  useEffect(() => {
    // 1. Initialize AV recording
    navigator.mediaDevices.getUserMedia({ video: true, audio: true })
      .then((stream) => {
        setLocalStream(stream);
        if (localVideoRef.current) localVideoRef.current.srcObject = stream;

        // Establish signaling socket links
        socketRef.current = io('http://localhost:5000');
        socketRef.current.emit('join-room', { roomCode, userName });

        // 2. Negotiate WebRTC with pre-existing socket occupants
        socketRef.current.on('all-users-in-room', (users) => {
          users.forEach((existingUser) => {
            const peer = createPeer(existingUser.id, socketRef.current.id, stream);
            peersRef.current.push({
              peerId: existingUser.id,
              peerName: existingUser.userName,
              peerObject: peer
            });
          });
        });

        // 3. Hear incoming WebRTC Offer SDP
        socketRef.current.on('webrtc-offer-received', ({ senderId, sdpOffer, senderName }) => {
          const peer = addPeer(senderId, sdpOffer, stream);
          peersRef.current.push({
            peerId: senderId,
            peerName: senderName,
            peerObject: peer
          });
        });

        // 4. Hear incoming WebRTC Answer SDP
        socketRef.current.on('webrtc-answer-received', ({ senderId, sdpAnswer }) => {
          const peerTuple = peersRef.current.find(p => p.peerId === senderId);
          if (peerTuple) peerTuple.peerObject.signal(sdpAnswer);
        });

        // 5. Exchanging ICE routing configs
        socketRef.current.on('ice-candidate-received', ({ senderId, candidate }) => {
          const peerTuple = peersRef.current.find(p => p.peerId === senderId);
          if (peerTuple) peerTuple.peerObject.signal(candidate);
        });

        // 6. Tidy up remote occupants on disconnect
        socketRef.current.on('user-left-room', (userId) => {
          const peerTuple = peersRef.current.find(p => p.peerId === userId);
          if (peerTuple) peerTuple.peerObject.destroy();
          peersRef.current = peersRef.current.filter(p => p.peerId !== userId);
          setRemoteStreams((prev) => prev.filter(obj => obj.peerId !== userId));
        });
      })
      .catch((err) => console.error('Media user permissions rejected:', err));

    return () => {
      localStream?.getTracks().forEach(track => track.stop());
      socketRef.current?.disconnect();
    };
  }, [roomCode, userName]);

  function createPeer(targetUserId, callerId, stream) {
    const peer = new Peer({ initiator: true, trickle: false, stream });
    peer.on('signal', (sdpOffer) => {
      socketRef.current.emit('send-webrtc-offer', { targetUserId, sdpOffer, senderName: userName });
    });
    peer.on('stream', (incomingStream) => {
      const name = peersRef.current.find(p => p.peerId === targetUserId)?.peerName || 'Partner';
      setRemoteStreams((prev) => [...prev.filter(s => s.peerId !== targetUserId), { peerId: targetUserId, name, stream: incomingStream }]);
    });
    return peer;
  }

  function addPeer(incomingOfferId, incomingOffer, stream) {
    const peer = new Peer({ initiator: false, trickle: false, stream });
    peer.on('signal', (sdpAnswer) => {
      socketRef.current.emit('send-webrtc-answer', { targetUserId: incomingOfferId, sdpAnswer });
    });
    peer.on('stream', (incomingStream) => {
      const name = peersRef.current.find(p => p.peerId === incomingOfferId)?.peerName || 'Partner';
      setRemoteStreams((prev) => [...prev.filter(s => s.peerId !== incomingOfferId), { peerId: incomingOfferId, name, stream: incomingStream }]);
    });
    return peer;
  }

  const toggleMic = () => {
    if (localStream) {
      localStream.getAudioTracks()[0].enabled = !micActive;
      setMicActive(!micActive);
    }
  };

  const toggleVideo = () => {
    if (localStream) {
      localStream.getVideoTracks()[0].enabled = !videoActive;
      setVideoActive(!videoActive);
    }
  };

  return (
    <div className="flex flex-col h-screen bg-[#202124] text-white">
      <div className="flex justify-between items-center px-6 py-3 border-b border-gray-700">
        <h1 className="text-lg font-medium">Room Code: {roomCode}</h1>
      </div>

      <div className="flex-1 grid grid-cols-1 md:grid-cols-2 gap-4 p-4 items-center">
        {/* Local Stream display */}
        <div className="relative rounded-lg overflow-hidden bg-gray-900 aspect-video">
          <video ref={localVideoRef} autoPlay playsInline muted className="w-full h-full object-cover transform -scale-x-100" />
          <span className="absolute bottom-3 left-3 bg-black/60 px-3 py-1 rounded text-sm font-light">You (userName)</span>
        </div>

        {/* Remote Active Stream grid */}
        {remoteStreams.map((peer) => (
          <RemoteVideoCard key={peer.peerId} stream={peer.stream} name={peer.name} />
        ))}
      </div>

      {/* Meet Toolbar Control deck */}
      <div className="bg-[#171717] py-4 flex justify-center gap-4">
        <button onClick={toggleMic} className={micActive ? 'px-4 py-2 rounded-full bg-[#3c4043]' : 'px-4 py-2 rounded-full bg-[#ea4335]'}>
          🎙️ {micActive ? 'Mic On' : 'Mic Off'}
        </button>
        <button onClick={toggleVideo} className={videoActive ? 'px-4 py-2 rounded-full bg-[#3c4043]' : 'px-4 py-2 rounded-full bg-[#ea4335]'}>
          📹 {videoActive ? 'Video On' : 'Video Off'}
        </button>
      </div>
    </div>
  );
}

function RemoteVideoCard({ stream, name }) {
  const vRef = useRef<HTMLVideoElement>(null);
  useEffect(() => { if (vRef.current) vRef.current.srcObject = stream; }, [stream]);
  return (
    <div className="relative rounded-lg overflow-hidden bg-gray-900 aspect-video">
      <video ref={vRef} autoPlay playsInline className="w-full h-full object-cover" />
      <span className="absolute bottom-3 left-3 bg-black/60 px-3 py-1 rounded text-sm font-light">name</span>
    </div>
  );
}"""

    val CLIENT_SIDE_RECORDING_JS = """// ==========================================
// CLIENT-SIDE WEBRTC RECORDER SERVICE FOR UZER MEET
// ==========================================
import { useEffect, useRef, useState } from 'react';

export function useMeetingRecorder() {
  const [isRecording, setIsRecording] = useState(false);
  const mediaRecorderRef = useRef<MediaRecorder | null>(null);
  const recordedChunksRef = useRef<Blob[]>([]);

  // Consolidates a local video stream and remote peer audio streams into a single container
  const startRecording = (localStream: MediaStream, remoteStreams: MediaStream[]) => {
    try {
      recordedChunksRef.current = [];
      const audioContext = new (window.AudioContext || (window as any).webkitAudioContext)();
      const dest = audioContext.createMediaStreamDestination();

      // 1. Add Local Mic track to Audio Destination
      if (localStream.getAudioTracks().length > 0) {
        const localSource = audioContext.createMediaStreamSource(localStream);
        localSource.connect(dest);
      }

      // 2. Add Remote audio tracks to same audio destination
      remoteStreams.forEach(stream => {
        if (stream.getAudioTracks().length > 0) {
          const remoteSource = audioContext.createMediaStreamSource(stream);
          remoteSource.connect(dest);
        }
      });

      // 3. Setup canvas to merge Local + Remote Video tracks side-by-side
      const canvas = document.createElement('canvas');
      canvas.width = 1280;
      canvas.height = 720;
      const ctx = canvas.getContext('2d');

      // Create video element tags to feed into canvas draws
      const videos = [localStream, ...remoteStreams].map(stream => {
        if (stream.getVideoTracks().length === 0) return null;
        const v = document.createElement('video');
        v.srcObject = stream;
        v.play().catch(() => {});
        return v;
      }).filter(v => v !== null) as HTMLVideoElement[];

      let drawLoopId: number;
      const drawFrame = () => {
        if (!ctx) return;
        ctx.fillStyle = '#1A1C1E';
        ctx.fillRect(0, 0, canvas.width, canvas.height);

        const count = videos.length;
        if (count > 0) {
          const cols = Math.ceil(Math.sqrt(count));
          const rows = Math.ceil(count / cols);
          const w = canvas.width / cols;
          const h = canvas.height / rows;

          videos.forEach((video, index) => {
            const col = index % cols;
            const row = Math.floor(index / cols);
            ctx.drawImage(video, col * w, row * h, w, h);
          });
        }
        drawLoopId = requestAnimationFrame(drawFrame);
      };
      
      // Start Drawing loop
      drawFrame();

      // 4. Capture consolidated stream from canvas (30fps) + combined audio track from mix node
      const canvasStream = canvas.captureStream(30);
      const combinedTracks = new MediaStream([
        ...canvasStream.getVideoTracks(),
        ...dest.stream.getAudioTracks()
      ]);

      // 5. Initialize MediaRecorder with standard VP8/AAC profile
      const options = { mimeType: 'video/webm;codecs=vp8,opus' };
      const recorder = new MediaRecorder(combinedTracks, options);

      recorder.ondataavailable = (event) => {
        if (event.data && event.data.size > 0) {
          recordedChunksRef.current.push(event.data);
        }
      };

      recorder.onstop = () => {
        cancelAnimationFrame(drawLoopId);
        audioContext.close();

        // Package fragments into a single downloadable .webm blob
        const blob = new Blob(recordedChunksRef.current, { type: 'video/webm' });
        const url = URL.createObjectURL(blob);
        
        // Auto trigger browser download
        const a = document.createElement('a');
        a.href = url;
        a.download = 'uzer_meet_recording_' + Date.now() + '.webm';
        document.body.appendChild(a);
        a.click();
        
        // Revoke URL memory references safely
        setTimeout(() => {
          document.body.removeChild(a);
          URL.revokeObjectURL(url);
        }, 300);
      };

      mediaRecorderRef.current = recorder;
      recorder.start(1000); // chunk slices every 1s
      setIsRecording(true);
      console.log('Client-side MediaRecorder engine started successfully.');
    } catch (e) {
      console.error('Failed to initialize client-side WebRTC recorder:', e);
    }
  };

  const stopRecording = () => {
    if (mediaRecorderRef.current && mediaRecorderRef.current.state !== 'inactive') {
      mediaRecorderRef.current.stop();
      setIsRecording(false);
    }
  };

  return { isRecording, startRecording, stopRecording };
}"""

    val SERVER_SIDE_RECORDING_DESC = """## Server-Side SFU Media Stream Recording Core Architecture
For scaled production apps, client-side recording becomes heavy since cellular devices must redraw layouts in real-time, straining memory resources.

A production-grade Server-side recording design functions as follows:

```
[Peer Client A] -- WebRTC Out --> [ SFU Server: Mediasoup / Janus ] -- RTP Stream --> [ Media Recorder Agent ]
[Peer Client B] -- WebRTC Out -->      (Relays Media Tracks)                          | Spawns Node.js Worker
[Peer Client C] -- WebRTC Out -->                                                     | Pipes video/audio to FFmpeg
                                                                                      v
                                                                             [ Unified MP4 Output ]
                                                                                      |
                                                                             Uploads to AWS S3
```

### Main Server-Side Components:
1. **RTP Consumer**: The server subscribes to all outgoing audio and video tracks published in the meeting room.
2. **Media Pipe Relayer**: It establishes a standard loopback address (GStreamer/rtpengine or named pipe socket) to feed raw payload bytes.
3. **FFmpeg Subprocess Engine**: The media worker spawns a live headless FFmpeg instance, mapping received RTP packages of individual peers as input indices, mixing or custom-tiling them on a virtual canvas, and packaging them directly into stable MP4/H264 format containers without frame drops.
4. **Cloud Storage Sync**: Upon meeting teardown, the processed recording file is automatically archived to a central cloud storage bucket (Google Cloud Storage/Amazon S3) and is delivered directly to clients via a secure CDN.
"""

    val SERVER_SIDE_RECORDING_JS = """// ==========================================
// SERVER_SIDE_RECORDING.JS: Node.js worker with Mediasoup & FFmpeg
// ==========================================
const { child_process, spawn } = require('child_process');
const fs = require('fs');

class ServerMeetingRecorder {
  constructor(roomCode) {
    this.roomCode = roomCode;
    this.ffmpegProcess = null;
    this.audioStreams = [];
    this.videoStreams = [];
  }

  // Spawns headless FFmpeg mixing sub-process receiving stream payloads over loopback
  async startRecordingSession(rtpPorts) {
    console.log(`Starting server-side recording worker for room: ${'$'}{this.roomCode}`);
    
    // Config SDPTemplate for active RTP payload inputs
    const sdpContent = `v=0
o=- 0 0 IN IP4 127.0.0.1
s=UZER MEET Server Live Stream
t=0 0
m=audio ${'$'}{rtpPorts.audio} RTP/AVP 111
a=rtpmap:111 opus/48000/2
m=video ${'$'}{rtpPorts.video} RTP/AVP 100
a=rtpmap:100 VP8/90000
`;

    fs.writeFileSync(`/tmp/input_${'$'}{this.roomCode}.sdp`, sdpContent);

    // Mix raw inputs using ffmpeg arguments
    const ffmpegArgs = [
      '-protocol_whitelist', 'file,rtp,udp',
      '-i', `/tmp/input_${'$'}{this.roomCode}.sdp`,
      '-c:v', 'libx264',
      '-preset', 'veryfast',
      '-profile:v', 'high',
      '-c:a', 'aac',
      '-b:a', '128k',
      '-y',
      `./recordings/uzer_server_sfu_${'$'}{this.roomCode}_${'$'}{Date.now()}.mp4`
    ];

    this.ffmpegProcess = spawn('ffmpeg', ffmpegArgs);

    this.ffmpegProcess.stderr.on('data', (data) => {
      // Monitor live frame transcoding statuses
      const log = data.toString();
      if (log.includes('frame=')) {
        console.log(`[FFmpeg Server Transcoding Progress]: ${'$'}{log.trim()}`);
      }
    });

    this.ffmpegProcess.on('close', (code) => {
      console.log(`FFmpeg worker exited with code ${'$'}{code}. File finalized.`);
      this.cleanupTempFiles();
    });
  }

  stopRecordingSession() {
    if (this.ffmpegProcess) {
      console.log('Sending stop/SIGINT to FFmpeg worker to finalize headers...');
      this.ffmpegProcess.kill('SIGINT');
    }
  }

  cleanupTempFiles() {
    try {
      fs.unlinkSync(`/tmp/input_${'$'}{this.roomCode}.sdp`);
    } catch (e) {}
  }
}

module.exports = { ServerMeetingRecorder };"""
}
