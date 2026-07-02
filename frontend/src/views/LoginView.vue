<script setup>
import { reactive, ref } from 'vue';import { useRouter } from 'vue-router';import { api } from '../api/index.js';import { ElMessage } from 'element-plus'
const router=useRouter(),loading=ref(false),form=reactive({username:'admin',password:''})
async function login(){loading.value=true;try{localStorage.setItem('ac-basic-token',btoa(unescape(encodeURIComponent(`${form.username}:${form.password}`))));await api.dashboard();ElMessage.success('登录成功');router.replace('/')}catch(e){localStorage.removeItem('ac-basic-token')}finally{loading.value=false}}
</script>
<template><div style="max-width:400px;margin:12vh auto"><el-card><template #header><strong>登录 tplink-ac</strong></template><el-form @submit.prevent="login"><el-form-item label="用户名"><el-input v-model="form.username"/></el-form-item><el-form-item label="密码"><el-input v-model="form.password" type="password" show-password @keyup.enter="login"/></el-form-item><el-button type="primary" :loading="loading" style="width:100%" @click="login">登录</el-button></el-form></el-card></div></template>
