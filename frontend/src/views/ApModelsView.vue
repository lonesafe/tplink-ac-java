<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api/index.js'

const list = ref([])
const loading = ref(false)
const keyword = ref('')
const detailVisible = ref(false)
const selected = ref(null)
const rawVisible = ref(false)
const selectedRaw = ref('')

/** 主表按型号聚合，每个型号只显示一行。 */
const models = computed(() => {
  const grouped = new Map()
  for (const item of list.value) {
    if (!grouped.has(item.model)) grouped.set(item.model, {
      model: item.model,
      modelId: item.modelId,
      hardwareVersions: new Set(),
      apMacs: new Set(),
      radios: new Map()
    })
    const model = grouped.get(item.model)
    model.hardwareVersions.add(item.hardwareVersion || 'unknown')
    model.apMacs.add(item.apMac)
    // 多台同型号AP的能力相同，详情中按Radio ID去重。
    if (!model.radios.has(item.radioId)) model.radios.set(item.radioId, item)
  }
  const q = keyword.value.trim().toLowerCase()
  return [...grouped.values()].map(model => ({
    ...model,
    hardwareVersionText: [...model.hardwareVersions].join(', '),
    radioList: [...model.radios.values()].sort((a, b) => a.radioId - b.radioId),
    frequencyText: [...new Set([...model.radios.values()].map(r => r.frequency))].join(' / '),
    radioCount: model.radios.size,
    apCount: model.apMacs.size
  })).filter(model => !q || [model.model, model.modelId, model.hardwareVersionText]
    .some(value => String(value || '').toLowerCase().includes(q)))
})

async function load() {
  loading.value = true
  try { list.value = await api.apModels() } finally { loading.value = false }
}

function showDetail(model) {
  selected.value = model
  detailVisible.value = true
}

function showRaw(row) {
  selectedRaw.value = row.rawHex || ''
  rawVisible.value = true
}

onMounted(load)
</script>

<template>
  <el-card>
    <div class="toolbar">
      <el-input v-model="keyword" clearable placeholder="搜索AP型号、型号ID或硬件版本" style="width:340px" />
      <el-button @click="load">刷新</el-button>
      <el-tag effect="plain">{{ models.length }} 个AP型号</el-tag>
    </div>
    <el-alert class="model-note" type="info" :closable="false"
      title="型号能力由AP上线时的 Join Request/private 0x51 自动生成。" />
    <el-table :data="models" v-loading="loading" empty-text="等待AP重新上线并上报型号能力">
      <el-table-column prop="model" label="AP型号" min-width="240" />
      <el-table-column prop="modelId" label="型号ID" min-width="130" />
      <el-table-column prop="hardwareVersionText" label="硬件版本" min-width="130" />
      <el-table-column prop="radioCount" label="Radio数量" width="110" />
      <el-table-column prop="frequencyText" label="支持频段" min-width="150" />
      <el-table-column prop="apCount" label="已发现AP" width="100" />
      <el-table-column label="能力" width="100" fixed="right">
        <template #default="{row}"><el-button link type="primary" @click="showDetail(row)">查看详情</el-button></template>
      </el-table-column>
    </el-table>
  </el-card>

  <el-dialog v-model="detailVisible" :title="selected ? `${selected.model} 型号详情` : '型号详情'" width="1050px">
    <template v-if="selected">
      <el-descriptions :column="3" border class="summary">
        <el-descriptions-item label="型号ID">{{ selected.modelId }}</el-descriptions-item>
        <el-descriptions-item label="硬件版本">{{ selected.hardwareVersionText }}</el-descriptions-item>
        <el-descriptions-item label="已发现AP">{{ selected.apCount }}</el-descriptions-item>
      </el-descriptions>
      <el-table :data="selected.radioList">
        <el-table-column prop="radioId" label="Radio" width="75" />
        <el-table-column label="频段" width="90">
          <template #default="{row}"><el-tag :type="row.frequency==='5G'?'warning':'success'">{{ row.frequency }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="maxSsid" label="最大SSID" width="90" />
        <el-table-column prop="maxClients" label="最大客户端" width="105" />
        <el-table-column label="功率 最小/默认/最大" width="165">
          <template #default="{row}">{{ row.minTxPower ?? '-' }} / {{ row.defaultTxPower ?? '-' }} / {{ row.maxTxPower ?? '-' }}</template>
        </el-table-column>
        <el-table-column prop="defaultBandwidth" label="默认带宽" width="95" />
        <el-table-column label="802.11ac" width="90">
          <template #default="{row}">{{ row.support11ac ? '支持' : '不支持' }}</template>
        </el-table-column>
        <el-table-column prop="allowedChannels" label="允许信道" min-width="210" show-overflow-tooltip />
        <el-table-column label="原始能力" width="95">
          <template #default="{row}"><el-button link @click="showRaw(row)">查看</el-button></template>
        </el-table-column>
      </el-table>
    </template>
  </el-dialog>

  <el-dialog v-model="rawVisible" title="private 0x51 Radio原始能力" width="760px" append-to-body>
    <el-input :model-value="selectedRaw" type="textarea" :rows="10" readonly />
  </el-dialog>
</template>

<style scoped>
.toolbar{display:flex;gap:12px;align-items:center;margin-bottom:14px}.model-note{margin-bottom:14px}.summary{margin-bottom:18px}
</style>
