<template>
  <span class="quiz-category-manager">
    <el-button size="mini" type="text" @click="open">管理分类</el-button>
    <el-dialog title="客观题 / 套卷分类管理" :visible.sync="visible" width="520px" append-to-body>
      <el-form inline size="small" @submit.native.prevent="save">
        <el-input v-model="name" maxlength="32" placeholder="输入分类名称" style="width:220px" />
        <el-button type="primary" :loading="saving" @click="save">{{ editing ? '保存修改' : '添加分类' }}</el-button>
        <el-button v-if="editing" @click="reset">取消</el-button>
      </el-form>
      <el-table :data="categories" size="small" border>
        <el-table-column prop="name" label="分类名称" />
        <el-table-column prop="code" label="标识" width="150" />
        <el-table-column label="操作" width="130">
          <template slot-scope="{ row }">
            <el-button type="text" @click="edit(row)">编辑</el-button>
            <el-button type="text" style="color:#f56c6c" :disabled="row.code==='cpp'||row.code==='python'" @click="remove(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <p class="quiz-muted">内置分类 C++、Python 可修改名称但不可删除；被题目或套卷使用的分类不能删除。</p>
    </el-dialog>
  </span>
</template>
<script>
import api from "@/common/api";
export default {
  name: "QuizCategoryManager",
  data: () => ({ visible:false, categories:[], name:"", editing:null, saving:false }),
  methods: {
    open() { this.visible=true; this.load(); },
    load() { return api.admin_getQuizCategoryList().then(res => { this.categories=res.data.data||[]; this.$emit("change", this.categories); }); },
    reset() { this.name=""; this.editing=null; },
    edit(row) { this.editing=row.code; this.name=row.name; },
    async save() {
      if (!this.name.trim()) return this.$message.warning("请输入分类名称");
      this.saving=true;
      try {
        if (this.editing) await api.admin_updateQuizCategory({code:this.editing,name:this.name.trim()});
        else await api.admin_createQuizCategory({name:this.name.trim()});
        this.$message.success("分类已保存"); this.reset(); await this.load();
      } catch(e) {} finally { this.saving=false; }
    },
    remove(row) {
      this.$confirm('确定删除分类“'+row.name+'”？','提示',{type:'warning'})
        .then(()=>api.admin_deleteQuizCategory(row.code))
        .then(()=>{this.$message.success("分类已删除");this.load();})
        .catch(()=>{});
    }
  }
};
</script>
