import { createApp } from 'vue';
import { createPinia } from 'pinia';
import router from './router';
import App from './App.vue';
import { initAnalytics } from './utils/analytics';

import './css/variables.css';
import 'remixicon/fonts/remixicon.css';

const app = createApp(App);
app.use(createPinia());
app.use(router);
app.mount('#app');
initAnalytics();
