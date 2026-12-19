<template>
  <div class="popup-admin">
    <el-card>
      <div slot="header" class="head">
        <span>弹窗公告管理（用户登录时弹出最新一条启用中的公告）</span>
        <el-button type="primary" size="small" @click="openEdit({})">新建弹窗公告</el-button>
      </div>
      <el-table :data="list" v-loading="loading" border>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="title" label="标题" min-width="200" />
        <el-table-column label="启用" width="90">
          <template slot-scope="s">
            <el-switch v-model="s.row.enabled" @change="toggleEnabled(s.row)" />
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="180">
          <template slot-scope="s">{{ s.row.gmtModified | localtime }}</template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template slot-scope="s">
            <el-button size="mini" @click="openEdit(s.row)">编辑</el-button>
            <el-button size="mini" type="danger" @click="remove(s.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog :title="form.id ? '编辑弹窗公告' : '新建弹窗公告'" :visible.sync="visible" width="720px">
      <el-form :model="form" label-width="80px">
        <el-form-item label="标题">
          <el-input v-model="form.title" placeholder="请输入弹窗公告标题" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="form.enabled" />
        </el-form-item>
        <el-form-item label="内容">
          <el-input type="textarea" :rows="8" v-model="form.content" placeholder="支持 Markdown 格式" />
        </el-form-item>
        <el-form-item label="预览" v-if="form.content">
          <div class="preview-box"><Markdown :content="form.content" /></div>
        </el-form-item>
      </el-form>
      <span slot="footer">
        <el-button @click="visible = false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </span>
    </el-dialog>
  </div>
</template>

<script>
import api from '@/common/api'
import Markdown from '@/components/oj/common/Markdown.vue'

export default {
  name: 'AdminPopupAnnouncement',
  components: { Markdown },
  data() {
    return {
      list: [],
      loading: false,
      visible: false,
      form: { title: '', content: '', enabled: true }
    }
  },
  mounted() {
    this.load()
  },
  methods: {
    load() {
      this.loading = true
      api.admin_getPopupAnnouncementList().then(res => {
        this.list = (res.data && res.data.data) || []
        this.loading = false
      }, () => { this.loading = false })
    },
    openEdit(row) {
      this.form = Object.assign({ title: '', content: '', enabled: true }, row)
      this.visible = true
    },
    toggleEnabled(row) {
      api.admin_savePopupAnnouncement(row).then(() => {
        this.$message.success(row.enabled ? '已启用' : '已停用')
        this.load()
      }, this.load)
    },
    save() {
      if (!this.form.title || !this.form.title.trim()) {
        return this.$message.error('标题不能为空')
      }
      api.admin_savePopupAnnouncement(this.form).then(() => {
        this.$message.success('保存成功')
        this.visible = false
        this.load()
      })
    },
    remove(row) {
      this.$confirm('确定删除该弹窗公告吗？', '提示', { type: 'warning' })
        .then(() => api.admin_deletePopupAnnouncement(row.id))
        .then(() => { this.$message.success('已删除'); this.load() })
        .catch(() => {})
    }
  }
}
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; }
.preview-box { border: 1px solid #e5e7eb; border-radius: 8px; padding: 10px 14px; max-height: 240px; overflow-y: auto; }
</style>
