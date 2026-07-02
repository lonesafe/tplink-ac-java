<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { api } from '../api/index.js'

const networks = ref([]), dialog = ref(false), formRef = ref()
const empty = () => ({ id:null, name:'', ssid:'', password:'', vlanId:1, radioMask:3, enabled:true, hidden:false, securityMode:'WPA2_PSK' })
const form = reactive(empty())
const rules = { name:[{required:true,message:'请输入名称'}], ssid:[{required:true,message:'请输入SSID'}], password:[{min:8,message:'密码至少8个字符'}] }
async function load(){ networks.value=await api.networks() }
function edit(row){ Object.assign(form, empty(), row ? JSON.parse(JSON.stringify(row)) : {}); dialog.value=true }
async function save(){ await formRef.value.validate(); form.id ? await api.updateNetwork(form.id,form) : await api.createNetwork(form); dialog.value=false; ElMessage.success('已保存'); await load() }
async function remove(row){ await ElMessageBox.confirm(`删除SSID ${row.ssid}？`,'删除'); await api.deleteNetwork(row.id); await load() }
async function apply(){ await api.applyNetworks(); ElMessage.success('已向所有在线AP下发配置') }
onMounted(load)
</script>

<template>
  <el-card>
    <div class="toolbar"><div><el-button type="primary" @click="edit()">新建无线服务</el-button><el-button type="success" @click="apply">应用到在线AP</el-button></div><el-button @click="load">刷新</el-button></div>
    <el-table :data="networks">
      <el-table-column prop="name" label="名称" />
      <el-table-column prop="ssid" label="SSID" />
      <el-table-column prop="securityMode" label="安全模式" />
      <el-table-column prop="vlanId" label="VLAN" width="90" />
      <el-table-column label="频段" width="130"><template #default="{row}">{{ row.radioMask===3?'2.4G + 5G':row.radioMask===1?'2.4G':'5G' }}</template></el-table-column>
      <el-table-column label="状态" width="100"><template #default="{row}"><el-tag :type="row.enabled?'success':'info'">{{ row.enabled?'启用':'停用' }}</el-tag></template></el-table-column>
      <el-table-column label="操作" width="150"><template #default="{row}"><el-button link type="primary" @click="edit(row)">编辑</el-button><el-button link type="danger" @click="remove(row)">删除</el-button></template></el-table-column>
    </el-table>
  </el-card>
  <el-dialog v-model="dialog" :title="form.id?'编辑无线服务':'新建无线服务'" width="520px">
    <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
      <el-form-item label="名称" prop="name"><el-input v-model="form.name" /></el-form-item>
      <el-form-item label="SSID" prop="ssid"><el-input v-model="form.ssid" maxlength="32" show-word-limit /></el-form-item>
      <el-form-item label="安全模式"><el-select v-model="form.securityMode" style="width:100%"><el-option label="WPA2-PSK" value="WPA2_PSK"/><el-option label="开放网络" value="OPEN"/></el-select></el-form-item>
      <el-form-item v-if="form.securityMode==='WPA2_PSK'" label="无线密码" prop="password"><el-input v-model="form.password" show-password /></el-form-item>
      <el-form-item label="VLAN"><el-input-number v-model="form.vlanId" :min="1" :max="4094" /></el-form-item>
      <el-form-item label="频段"><el-radio-group v-model="form.radioMask"><el-radio :value="1">2.4GHz</el-radio><el-radio :value="2">5GHz</el-radio><el-radio :value="3">双频</el-radio></el-radio-group></el-form-item>
      <el-form-item label="选项"><el-checkbox v-model="form.enabled">启用</el-checkbox><el-checkbox v-model="form.hidden">隐藏SSID</el-checkbox></el-form-item>
    </el-form>
    <template #footer><el-button @click="dialog=false">取消</el-button><el-button type="primary" @click="save">保存</el-button></template>
  </el-dialog>
</template>
