<template>
  <div class="sw-admin">
    <el-card>
      <div slot="header" class="head">
        <span>常用软件下载管理</span>
        <el-button type="primary" size="small" @click="openEdit({})">添加软件</el-button>
      </div>
      <el-table :data="list" v-loading="loading" border>
        <el-table-column prop="id" label="ID" width="65" />
        <el-table-column prop="name" label="软件名称" min-width="160" />
        <el-table-column prop="version" label="版本" width="90" />
        <el-table-column prop="category" label="分类" width="100" />
        <el-table-column label="大小" width="95">
          <template slot-scope="s">{{ fmtSize(s.row.fileSize) }}</template>
        </el-table-column>
        <el-table-column prop="downloads" label="下载量" width="80" />
        <el-table-column label="上架" width="80">
          <template slot-scope="s"><el-switch v-model="s.row.status" @change="toggleStatus(s.row)" /></template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template slot-scope="s">
            <el-button size="mini" @click="openEdit(s.row)">编辑</el-button>
            <el-button size="mini" type="danger" @click="remove(s.row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog :title="form.id ? '编辑软件' : '添加软件'" :visible.sync="visible" width="620px">
      <el-form :model="form" label-width="90px">
        <el-form-item label="软件名称"><el-input v-model="form.name" placeholder="如 Dev-C++ / VS Code / Python" /></el-form-item>
        <el-form-item label="版本号"><el-input v-model="form.version" placeholder="如 6.3 / 3.12" /></el-form-item>
        <el-form-item label="分类"><el-input v-model="form.category" placeholder="如 编译器 / IDE / 实用工具" /></el-form-item>
        <el-form-item label="上传文件">
          <el-upload drag :action="'/api/admin/software/upload'" :headers="uploadHeaders"
            :show-file-list="false" :on-progress="onProg" :on-success="onOk" :on-error="onErr">
            <i class="el-icon-upload"></i>
            <div class="el-upload__text">拖拽安装包/压缩包到此处，或<em>点击上传</em>（最大 512MB）</div>
          </el-upload>
          <el-progress v-if="pct > 0 && pct < 100" :percentage="pct" style="margin-top:6px" />
          <div v-if="form.fileName" style="font-size:12px;color:#16a34a;margin-top:4px">
            已上传：{{ form.fileName }}（{{ fmtSize(form.fileSize) }}）
          </div>
        </el-form-item>
        <el-form-item label="或外链地址">
          <el-input v-model="form.fileUrl" placeholder="上传后自动填充，也可直接填 https://... 网盘/官网直链" />
        </el-form-item>
        <el-form-item label="排序"><el-input-number v-model="form.rank" /></el-form-item>
        <el-form-item label="上架"><el-switch v-model="form.status" /></el-form-item>
        <el-form-item label="简介"><el-input type="textarea" :rows="3" v-model="form.description" /></el-form-item>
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

export default {
  name: 'AdminSoftware',
  data() {
    return { list: [], loading: false, visible: false, pct: 0, form: {} }
  },
  computed: {
    uploadHeaders() { return { Authorization: localStorage.getItem('token') || '', 'Url-Type': 'admin' } }
  },
  mounted() { this.load() },
  methods: {
    load() {
      this.loading = true
      api.admin_getSoftwareList().then(res => {
        this.list = (res.data && res.data.data) || []
        this.loading = false
      }, () => { this.loading = false })
    },
    fmtSize(n) {
      n = Number(n) || 0
      if (!n) return '外链'
      if (n >= 1048576) return (n / 1048576).toFixed(1) + ' MB'
      if (n >= 1024) return (n / 1024).toFixed(0) + ' KB'
      return n + ' B'
    },
    openEdit(row) {
      this.pct = 0
      this.form = Object.assign({ name: '', version: '', category: '', description: '', fileUrl: '', fileName: '', fileSize: 0, status: true, rank: 0 }, row)
      this.visible = true
    },
    onProg(e) { this.pct = Math.floor(e.percent || 0) },
    onOk(r) {
      this.pct = 0
      if (r && r.status === 200) {
        this.$set(this.form, 'fileUrl', r.data.fileUrl)
        this.$set(this.form, 'fileName', r.data.fileName)
        this.$set(this.form, 'fileSize', r.data.fileSize)
        if (!this.form.name) this.$set(this.form, 'name', r.data.fileName)
        this.$message.success('文件上传成功')
      } else {
        this.$message.error((r && r.msg) || '上传失败')
      }
    },
    onErr() { this.pct = 0; this.$message.error('上传失败') },
    toggleStatus(row) {
      api.admin_saveSoftware(row).then(() => { this.$message.success(row.status ? '已上架' : '已下架'); this.load() }, this.load)
    },
    save() {
      api.admin_saveSoftware(this.form).then(() => {
        this.$message.success('保存成功'); this.visible = false; this.load()
      })
    },
    remove(row) {
      this.$confirm('确定删除该软件吗？', '提示', { type: 'warning' })
        .then(() => api.admin_deleteSoftware(row.id))
        .then(() => { this.$message.success('已删除'); this.load() })
        .catch(() => {})
    }
  }
}
</script>

<style scoped>
.head { display: flex; justify-content: space-between; align-items: center; }
.sw-admin >>> .el-upload, .sw-admin >>> .el-upload-dragger { width: 100%; }
.sw-admin >>> .el-upload-dragger { height: 110px; padding-top: 10px; }
</style>
