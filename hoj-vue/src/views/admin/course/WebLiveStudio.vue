<template>
  <el-dialog :title="'网页开播 - ' + (lessonTitle || '直播课时')" :visible.sync="innerVisible" width="820px"
    :close-on-click-modal="false" @close="stopAll">
    <div class="studio">
      <div class="preview-wrap">
        <video ref="preview" autoplay muted playsinline class="preview-video"></video>
        <div v-if="!previewing" class="preview-mask">
          <i class="el-icon-video-camera" style="font-size:44px;margin-bottom:8px"></i>
          <div>选择画面来源后点击「开启预览」或直接「开始直播」</div>
        </div>
        <div v-if="publishing" class="live-badge">
          <span class="dot"></span> 直播中 {{ durationText }}
        </div>
      </div>

      <div class="controls">
        <div class="ctrl-row">
          <span class="lbl">画面来源：</span>
          <el-radio-group v-model="mode" size="small" :disabled="publishing" @change="onModeChange">
            <el-radio-button label="screen">仅屏幕共享</el-radio-button>
            <el-radio-button label="camera">仅摄像头</el-radio-button>
            <el-radio-button label="both">屏幕 + 摄像头画中画</el-radio-button>
          </el-radio-group>
          <el-checkbox v-model="useMic" :disabled="publishing" style="margin-left:12px">开启麦克风</el-checkbox>
          <el-button v-if="publishing && useMic" size="mini" :type="micMuted ? 'warning' : 'info'" plain @click="toggleMic">
            {{ micMuted ? '取消静音' : '静音麦克风' }}
          </el-button>
        </div>

        <div class="ctrl-row" style="margin-top:10px">
          <span class="lbl">推流线路：</span>
          <el-radio-group v-model="pushRoute" size="mini" :disabled="publishing">
            <el-radio-button label="direct">直连源站 (默认)</el-radio-button>
            <el-radio-button label="accel">加速线路 (fastojtl.akioi.top)</el-radio-button>
          </el-radio-group>
        </div>

        <div class="ctrl-row" style="justify-content:space-between;margin-top:12px">
          <div class="status-text">
            推流码：<code>{{ streamKey }}</code> · 状态：
            <el-tag size="mini" :type="publishing ? 'danger' : (connecting ? 'warning' : 'info')">
              {{ publishing ? '正在推流' : (connecting ? '连接中...' : '未开播') }}
            </el-tag>
          </div>
          <div>
            <el-button size="small" :disabled="publishing || connecting" @click="startPreview">开启预览</el-button>
            <el-button v-if="!publishing" size="small" type="danger" :loading="connecting" @click="startLive">
              开始直播
            </el-button>
            <el-button v-else size="small" type="warning" @click="stopLive">结束直播</el-button>
          </div>
        </div>
      </div>

      <div class="tip">
        提示：浏览器需在 HTTPS 下使用摄像头/麦克风/屏幕共享。开始直播后，学生端约 3~6 秒即可看到画面。
      </div>
    </div>
  </el-dialog>
</template>

<script>
export default {
  name: 'WebLiveStudio',
  props: {
    visible: { type: Boolean, default: false },
    streamKey: { type: String, default: '' },
    lessonTitle: { type: String, default: '' }
  },
  data() {
    return {
      mode: 'screen',
      pushRoute: 'direct',
      useMic: true,
      micMuted: false,
      previewing: false,
      connecting: false,
      publishing: false,
      seconds: 0,
      timer: null,
      pc: null,
      screenStream: null,
      camStream: null,
      micStream: null,
      mixedStream: null,
      audioCtx: null,
      drawWorker: null,
      canvas: null
    }
  },
  computed: {
    innerVisible: {
      get() { return this.visible },
      set(v) { this.$emit('update:visible', v) }
    },
    durationText() {
      const h = String(Math.floor(this.seconds / 3600)).padStart(2, '0')
      const m = String(Math.floor((this.seconds % 3600) / 60)).padStart(2, '0')
      const s = String(this.seconds % 60).padStart(2, '0')
      return `${h}:${m}:${s}`
    }
  },
  beforeDestroy() {
    this.stopAll()
  },
  methods: {
    onModeChange() {
      if (this.previewing && !this.publishing) this.startPreview()
    },
    toggleMic() {
      this.micMuted = !this.micMuted
      if (this.micStream) {
        this.micStream.getAudioTracks().forEach(t => { t.enabled = !this.micMuted })
      }
    },
    stopMedia() {
      if (this.drawWorker) { this.drawWorker.terminate(); this.drawWorker = null }
      if (this.audioCtx) { try { this.audioCtx.close() } catch (e) {} this.audioCtx = null }
      ;[this.screenStream, this.camStream, this.micStream, this.mixedStream].forEach(st => {
        if (st) st.getTracks().forEach(t => t.stop())
      })
      this.screenStream = null
      this.camStream = null
      this.micStream = null
      this.mixedStream = null
      this.previewing = false
      if (this.$refs.preview) this.$refs.preview.srcObject = null
    },
    async buildStream() {
      this.stopMedia()
      if (!navigator.mediaDevices) {
        throw new Error('当前浏览器不支持媒体采集，请使用最新版 Chrome/Edge 并通过 HTTPS 访问')
      }
      if (this.mode === 'screen' || this.mode === 'both') {
        this.screenStream = await navigator.mediaDevices.getDisplayMedia({
          video: { width: { ideal: 1280 }, height: { ideal: 720 }, frameRate: { ideal: 24 } },
          audio: true
        })
      }
      if (this.mode === 'camera' || this.mode === 'both') {
        this.camStream = await navigator.mediaDevices.getUserMedia({
          video: { width: { ideal: 1280 }, height: { ideal: 720 }, frameRate: { ideal: 24 } },
          audio: false
        })
      }
      if (this.useMic) {
        try {
          this.micStream = await navigator.mediaDevices.getUserMedia({ audio: true, video: false })
          this.micMuted = false
        } catch (e) {
          this.$message.warning('未能获取麦克风权限，将以无麦克风模式继续')
        }
      }

      let videoTrack = null
      if (this.mode === 'screen') {
        videoTrack = this.screenStream.getVideoTracks()[0]
      } else if (this.mode === 'camera') {
        videoTrack = this.camStream.getVideoTracks()[0]
      } else {
        // Composite screen + camera PiP on canvas
        const canvas = document.createElement('canvas')
        canvas.width = 1280
        canvas.height = 720
        const ctx = canvas.getContext('2d')
        const sv = document.createElement('video')
        sv.srcObject = this.screenStream; sv.muted = true; await sv.play()
        const cv = document.createElement('video')
        cv.srcObject = this.camStream; cv.muted = true; await cv.play()
        const draw = () => {
          ctx.fillStyle = '#000'
          ctx.fillRect(0, 0, canvas.width, canvas.height)
          if (sv.readyState >= 2) ctx.drawImage(sv, 0, 0, canvas.width, canvas.height)
          if (cv.readyState >= 2) {
            const w = 280, h = 158
            ctx.drawImage(cv, canvas.width - w - 20, canvas.height - h - 20, w, h)
          }
        }
        draw()
        // Use a Web Worker ticker so minimizing/switching away from the browser never freezes frames
        const workerBlob = new Blob(['setInterval(() => postMessage(0), 42)'], { type: 'application/javascript' })
        this.drawWorker = new Worker(URL.createObjectURL(workerBlob))
        this.drawWorker.onmessage = draw
        this.canvas = canvas
        videoTrack = canvas.captureStream(24).getVideoTracks()[0]
      }

      const tracks = []
      if (videoTrack) tracks.push(videoTrack)

      // Mix screen audio + mic audio if both exist
      const screenAudios = this.screenStream ? this.screenStream.getAudioTracks() : []
      const micAudios = this.micStream ? this.micStream.getAudioTracks() : []
      if (screenAudios.length && micAudios.length) {
        const AudioCtx = window.AudioContext || window.webkitAudioContext
        this.audioCtx = new AudioCtx()
        const dest = this.audioCtx.createMediaStreamDestination()
        this.audioCtx.createMediaStreamSource(new MediaStream(screenAudios)).connect(dest)
        this.audioCtx.createMediaStreamSource(new MediaStream(micAudios)).connect(dest)
        tracks.push(...dest.stream.getAudioTracks())
      } else if (micAudios.length) {
        tracks.push(micAudios[0])
      } else if (screenAudios.length) {
        tracks.push(screenAudios[0])
      }

      this.mixedStream = new MediaStream(tracks)
      if (this.$refs.preview) {
        this.$refs.preview.srcObject = this.mixedStream
      }
      this.previewing = true
      return this.mixedStream
    },
    async startPreview() {
      try {
        await this.buildStream()
      } catch (e) {
        this.$message.error(e.message || '获取摄像头/屏幕失败')
      }
    },
    async startLive() {
      if (!this.streamKey) {
        return this.$message.error('推流码为空，请先保存课程大纲生成推流码')
      }
      this.connecting = true
      try {
        const stream = this.mixedStream || await this.buildStream()
        const pc = new RTCPeerConnection({ iceServers: [] })
        this.pc = pc
        stream.getTracks().forEach(t => pc.addTrack(t, stream))

        const offer = await pc.createOffer()
        await pc.setLocalDescription(offer)

        const url = `/rtc/v1/whip/?app=live&stream=${encodeURIComponent(this.streamKey)}`
        const resp = await fetch(url, {
          method: 'POST',
          headers: { 'Content-Type': 'application/sdp' },
          body: offer.sdp
        })
        if (!resp.ok) {
          throw new Error(`推流握手失败 (HTTP ${resp.status})`)
        }
        let answerSdp = await resp.text()
        if (this.pushRoute === 'accel') {
          answerSdp = answerSdp.replace(/223\.78\.82\.14/g, 'fastojtl.akioi.top')
        }
        await pc.setRemoteDescription({ type: 'answer', sdp: answerSdp })

        this.publishing = true
        this.seconds = 0
        this.timer = setInterval(() => { this.seconds++ }, 1000)
        this.$message.success('已开始网页直播！')
        this.$emit('live-started')
      } catch (e) {
        this.$message.error(e.message || '开启直播失败')
        this.stopRtcOnly()
      } finally {
        this.connecting = false
      }
    },
    stopRtcOnly() {
      if (this.timer) { clearInterval(this.timer); this.timer = null }
      if (this.pc) { try { this.pc.close() } catch (e) {} this.pc = null }
      this.publishing = false
    },
    stopLive() {
      this.stopRtcOnly()
      this.$message.info('直播已结束')
      this.$emit('live-stopped')
    },
    stopAll() {
      const wasPublishing = this.publishing
      this.stopRtcOnly()
      this.stopMedia()
      if (wasPublishing) this.$emit('live-stopped')
    }
  }
}
</script>

<style scoped>
.preview-wrap { position: relative; width: 100%; aspect-ratio: 16/9; background: #111827; border-radius: 10px; overflow: hidden; }
.preview-video { width: 100%; height: 100%; object-fit: contain; display: block; }
.preview-mask { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; color: #9ca3af; font-size: 14px; }
.live-badge { position: absolute; top: 12px; left: 12px; background: rgba(220, 38, 38, .9); color: #fff; padding: 4px 10px; border-radius: 999px; font-size: 12px; font-weight: 600; display: flex; align-items: center; gap: 6px; }
.dot { width: 8px; height: 8px; border-radius: 50%; background: #fff; animation: p 1.2s infinite; }
@keyframes p { 0%, 100% { opacity: 1; } 50% { opacity: .25; } }
.controls { margin-top: 14px; background: #f8fafc; border: 1px solid #e5e7eb; border-radius: 8px; padding: 12px; }
.ctrl-row { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.lbl { font-size: 13px; color: #374151; font-weight: 600; }
.status-text { font-size: 13px; color: #4b5563; }
.status-text code { background: #fff; padding: 2px 6px; border: 1px solid #e5e7eb; border-radius: 4px; font-weight: 600; }
.tip { margin-top: 10px; font-size: 12px; color: #6b7280; }
</style>
