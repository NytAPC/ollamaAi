import { defineConfig, loadEnv } from 'vite';
import vue from '@vitejs/plugin-vue';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '');
  const apiBase = env.VITE_API_BASE || 'http://127.0.0.1:19003';
  const devPort = Number(env.VITE_DEV_PORT) || 19004;

  return {
    plugins: [vue()],
    server: {
      host: true,
      port: devPort,
      proxy: {
        '/api': {
          target: apiBase,
          changeOrigin: true
        }
      }
    }
  };
});

