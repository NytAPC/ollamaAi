import { createApp } from 'vue';
import { createPinia } from 'pinia';
import ArcoVue from '@arco-design/web-vue';
import ArcoVueIcon from '@arco-design/web-vue/es/icon';
import App from './App.vue';
import router from './router';
import './styles/main.css';
import '@arco-design/web-vue/dist/arco.css';

createApp(App).use(createPinia()).use(router).use(ArcoVue).use(ArcoVueIcon).mount('#app');

