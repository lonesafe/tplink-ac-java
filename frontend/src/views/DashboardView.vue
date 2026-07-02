<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { api } from '../api/index.js'

const stats = ref({ total: 0, online: 0, offline: 0, configuring: 0 })
const aps = ref([])
let timer
async function load() { stats.value = await api.dashboard(); aps.value = (await api.aps()).slice(0, 6) }
onMounted(() => { load(); timer = setInterval(load, 5000) })
onBeforeUnmount(() => clearInterval(timer))
</script>

<template>
  <div class="card-grid">
    <el-card class="stat-card"><div class="stat-label">AP总数</div><div class="stat-value">{{ stats.total }}</div></el-card>
    <el-card class="stat-card"><div class="stat-label">在线</div><div class="stat-value" style="color:#35b56a">{{ stats.online }}</div></el-card>
    <el-card class="stat-card"><div class="stat-label">离线</div><div class="stat-value">{{ stats.offline }}</div></el-card>
    <el-card class="stat-card"><div class="stat-label">正在上线</div><div class="stat-value" style="color:#e6a23c">{{ stats.configuring }}</div></el-card>
  </div>
  <el-card style="margin-top:18px">
    <template #header><strong>最近接入的AP</strong></template>
    <el-table :data="aps" empty-text="等待AP发送Discovery Request">
      <el-table-column label="状态" width="140"><template #default="{row}"><span :class="`state-dot state-${row.state}`"></span>{{ row.state }}</template></el-table-column>
      <el-table-column prop="name" label="名称" />
      <el-table-column prop="model" label="型号" />
      <el-table-column prop="mac" label="MAC" width="180" />
      <el-table-column prop="ip" label="地址" />
      <el-table-column prop="lastSeen" label="最后通信" width="190" />
    </el-table>
  </el-card>
</template>
