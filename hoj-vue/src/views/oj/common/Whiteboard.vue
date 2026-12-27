<template>
  <div class="wb-wrap">
    <div class="wb-bar">
      <span class="wb-title"><i class="el-icon-edit-outline"></i> 在线画板（Excalidraw）</span>
      <el-button size="mini" type="primary" plain icon="el-icon-full-screen" @click="openFull">新窗口全屏打开</el-button>
    </div>
    <iframe src="/excalidraw/" class="wb-frame" allowfullscreen allow="clipboard-read; clipboard-write"></iframe>
  </div>
</template>

<script>
export default {
  name: 'Whiteboard',
  methods: {
    openFull() {
      window.open('/excalidraw/', '_blank')
    }
  }
}
</script>

<style scoped>
.wb-wrap { display: flex; flex-direction: column; height: calc(100vh - 80px); margin: -10px auto 0; max-width: 100%; }
.wb-bar { display: flex; justify-content: space-between; align-items: center; padding: 6px 14px; background: #fff; border-bottom: 1px solid #e5e7eb; }
.wb-title { font-size: 14px; font-weight: 700; color: #1f2937; }
.wb-frame { flex: 1; width: 100%; border: 0; background: #fff; }
</style>
