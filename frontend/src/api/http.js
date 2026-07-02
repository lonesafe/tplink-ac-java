import axios from 'axios'
import { ElMessage } from 'element-plus'

const http = axios.create({ baseURL: '/api', timeout: 10000 })

http.interceptors.request.use(config => {
  const token = localStorage.getItem('ac-basic-token')
  if (token) config.headers.Authorization = `Basic ${token}`
  return config
})

http.interceptors.response.use(response => {
  const body = response.data
  if (!body.success) return Promise.reject(new Error(body.message))
  return body.data
}, error => {
  if (error.response?.status === 401) {
    localStorage.removeItem('ac-basic-token')
    if (location.pathname !== '/login') location.href = '/login'
  }
  const message = error.response?.data?.message || error.message || '请求失败'
  ElMessage.error(message)
  return Promise.reject(error)
})

export default http
