<script setup>
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../api/index.js'

const route = useRoute(), ap = ref({}), events = ref([])
async function load() { const mac = route.params.mac; [ap.value, events.value] = await Promise.all([api.ap(mac), api.events(mac)]) }
onMounted(load)
</script>

<template>
  <div class="detail-grid">
    <el-card><template #header><strong>设备信息</strong></template>
      <el-descriptions :column="1" border>
        <el-descriptions-item label="状态"><span :class="`state-dot state-${ap.state}`"></span>{{ ap.state }}</el-descriptions-item>
        <el-descriptions-item label="名称">{{ ap.name }}</el-descriptions-item>
        <el-descriptions-item label="型号">{{ ap.model }}</el-descriptions-item>
        <el-descriptions-item label="MAC">{{ ap.mac }}</el-descriptions-item>
        <el-descriptions-item label="序列号">{{ ap.serialNumber }}</el-descriptions-item>
        <el-descriptions-item label="管理地址">{{ ap.ip }}:{{ ap.port }}</el-descriptions-item>
        <el-descriptions-item label="Radio数量">{{ ap.radioCount }}</el-descriptions-item>
        <el-descriptions-item label="最后通信">{{ ap.lastSeen }}</el-descriptions-item>
      </el-descriptions>
    </el-card>
    <el-card><template #header><strong>生命周期事件</strong></template>
      <el-timeline><el-timeline-item v-for="item in events" :key="item.id" :timestamp="item.createdAt" placement="top">
        <strong>{{ item.eventType }}</strong><div style="color:#667;margin-top:4px">{{ item.detail }}</div>
      </el-timeline-item></el-timeline>
    </el-card>
  </div>
</template>
