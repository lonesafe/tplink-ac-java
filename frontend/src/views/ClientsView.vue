<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { api } from '../api/index.js'
const clients=ref([]),aps=ref([]),apMac=ref(''),loading=ref(false);let timer
async function load(){loading.value=true;try{clients.value=await api.clients(apMac.value);if(!aps.value.length)aps.value=await api.aps()}finally{loading.value=false}}
onMounted(()=>{load();timer=setInterval(load,5000)});onBeforeUnmount(()=>clearInterval(timer))
</script>
<template><el-card><div class="toolbar"><el-select v-model="apMac" clearable placeholder="全部AP" style="width:280px" @change="load"><el-option v-for="ap in aps" :key="ap.mac" :label="`${ap.name||ap.model} (${ap.mac})`" :value="ap.mac"/></el-select><el-button @click="load">刷新</el-button></div>
<el-table v-loading="loading" :data="clients"><el-table-column prop="mac" label="客户端MAC" width="180"/><el-table-column prop="apMac" label="AP MAC" width="180"/><el-table-column prop="radioId" label="Radio"/><el-table-column prop="wlanId" label="WLAN"/><el-table-column prop="rssi" label="RSSI"/><el-table-column prop="ip" label="IP"/><el-table-column prop="lastSeen" label="最后活动" width="190"/></el-table></el-card></template>
