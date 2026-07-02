<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { DataBoard, Connection, Setting, User, Upload, Tools, Cpu } from '@element-plus/icons-vue'

const route = useRoute()
const title = computed(() => route.meta.title || 'TP-LINK AC')
</script>

<template>
  <router-view v-if="route.path==='/login'" />
  <el-container v-else class="layout">
    <el-aside width="220px" class="sidebar">
      <div class="brand"><span class="brand-mark">AC</span><div><strong>tplink-ac</strong><small>CAPWAP Controller</small></div></div>
      <el-menu router :default-active="route.path" background-color="#101923" text-color="#aebbc8" active-text-color="#fff">
        <el-menu-item index="/"><el-icon><DataBoard /></el-icon><span>运行总览</span></el-menu-item>
        <el-menu-item index="/aps"><el-icon><Connection /></el-icon><span>AP管理</span></el-menu-item>
        <el-menu-item index="/ap-models"><el-icon><Cpu /></el-icon><span>AP型号管理</span></el-menu-item>
        <el-menu-item index="/wireless"><el-icon><Setting /></el-icon><span>无线服务</span></el-menu-item>
        <el-menu-item index="/clients"><el-icon><User /></el-icon><span>无线客户端</span></el-menu-item>
        <el-menu-item index="/firmware"><el-icon><Upload /></el-icon><span>固件管理</span></el-menu-item>
        <el-menu-item index="/native-configs"><el-icon><Tools /></el-icon><span>原生配置</span></el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header"><h2>{{ title }}</h2><el-tag type="success" effect="plain">UDP 5246</el-tag></el-header>
      <el-main class="content"><router-view /></el-main>
    </el-container>
  </el-container>
</template>
