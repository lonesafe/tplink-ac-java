<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api/index.js'

const router = useRouter()
const aps = ref([]), loading = ref(false), keyword = ref('')
let timer
async function load() { loading.value = true; try { aps.value = await api.aps() } finally { loading.value = false } }
function filtered() { const q = keyword.value.toLowerCase(); return aps.value.filter(a => !q || [a.name,a.mac,a.ip,a.model].some(v => v?.toLowerCase().includes(q))) }
async function action(type, row) {
  if (type === 'reboot') await ElMessageBox.confirm(`确认重启 ${row.mac}？`, '重启AP')
  await (type === 'sync' ? api.syncAp(row.mac) : api.rebootAp(row.mac)); ElMessage.success('命令已发送')
}
onMounted(() => { load(); timer = setInterval(load, 5000) }); onBeforeUnmount(() => clearInterval(timer))
</script>

<template>
  <el-card>
    <div class="toolbar"><el-input v-model="keyword" placeholder="搜索名称、MAC、IP或型号" clearable style="width:320px"/><el-button @click="load">刷新</el-button></div>
    <el-table v-loading="loading" :data="filtered()" row-key="mac">
      <el-table-column label="状态" width="145"><template #default="{row}"><span :class="`state-dot state-${row.state}`"></span>{{ row.state }}</template></el-table-column>
      <el-table-column prop="name" label="名称" min-width="130" />
      <el-table-column prop="model" label="型号" min-width="170" show-overflow-tooltip />
      <el-table-column prop="mac" label="MAC" width="180" />
      <el-table-column label="管理地址" width="180"><template #default="{row}">{{ row.ip }}:{{ row.port }}</template></el-table-column>
      <el-table-column prop="radioCount" label="Radio" width="80" />
      <el-table-column label="操作" width="250" fixed="right"><template #default="{row}">
        <el-button link type="primary" @click="router.push(`/aps/${encodeURIComponent(row.mac)}`)">详情</el-button>
        <el-button link type="primary" :disabled="row.state!=='RUN'" @click="action('sync',row)">同步</el-button>
        <el-button link type="danger" :disabled="row.state!=='RUN'" @click="action('reboot',row)">重启</el-button>
      </template></el-table-column>
    </el-table>
  </el-card>
</template>
