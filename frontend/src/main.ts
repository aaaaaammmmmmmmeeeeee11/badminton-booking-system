import { createApp } from 'vue'
import { ElLoadingDirective } from 'element-plus'
import 'element-plus/es/components/loading/style/css'
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import App from './App.vue'
import router from './router'
import { createPinia } from 'pinia'
import './styles.css'

const app = createApp(App)

app.use(createPinia())
app.use(router)
app.directive('loading', ElLoadingDirective)
app.mount('#app')
