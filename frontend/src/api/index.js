import http from './http.js'

export const api = {
  dashboard: () => http.get('/dashboard'),
  aps: () => http.get('/aps'),
  ap: mac => http.get(`/aps/${encodeURIComponent(mac)}`),
  events: mac => http.get(`/aps/${encodeURIComponent(mac)}/events`),
  syncAp: mac => http.post(`/aps/${encodeURIComponent(mac)}/sync`),
  rebootAp: mac => http.post(`/aps/${encodeURIComponent(mac)}/reboot`),
  deleteAp: mac => http.delete(`/aps/${encodeURIComponent(mac)}`),
  apModels: () => http.get('/ap-models'),
  networks: () => http.get('/wireless-networks'),
  createNetwork: data => http.post('/wireless-networks', data),
  updateNetwork: (id, data) => http.put(`/wireless-networks/${id}`, data),
  deleteNetwork: id => http.delete(`/wireless-networks/${id}`),
  applyNetworks: () => http.post('/wireless-networks/apply')
  ,clients: apMac => http.get('/clients', { params: { apMac: apMac || undefined } })
  ,firmware: () => http.get('/firmware')
  ,uploadFirmware: data => http.post('/firmware', data)
  ,deleteFirmware: id => http.delete(`/firmware/${id}`)
  ,applyFirmware: (id, mac) => http.post(`/firmware/${id}/apply/${encodeURIComponent(mac)}`)
  ,nativeConfigs: () => http.get('/native-configs')
  ,createNativeConfig: data => http.post('/native-configs', data)
  ,updateNativeConfig: (id, data) => http.put(`/native-configs/${id}`, data)
  ,deleteNativeConfig: id => http.delete(`/native-configs/${id}`)
}
