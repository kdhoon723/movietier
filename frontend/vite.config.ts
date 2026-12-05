//20241476-김도훈-(2026-12-05)
// Vite 설정: 개발 서버 5174, /api·/admin은 Tomcat(18480)으로 넘긴다
import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

const backend = 'http://127.0.0.1:18480';

export default defineConfig({
  plugins: [react()],
  server: {
    host: '127.0.0.1',
    port: 5174,
    strictPort: true,
    proxy: {
      '/api': backend,
      '/admin': backend,
    },
  },
  css: {
    preprocessorOptions: {
      scss: {
        // Bootstrap 5.3 Sass가 내는 Dart Sass 경고(@import 등)는 라이브러리 쪽 문제라 숨긴다
        quietDeps: true,
        silenceDeprecations: ['import', 'global-builtin', 'color-functions', 'if-function'],
      },
    },
  },
  build: {
    outDir: 'dist',
    // CSS를 파일 하나(assets/app-해시.css)로 만든다. 관리자 JSP는 서버 시작 때 index.html에서 이 이름을 읽어 쓴다(AppAssets)
    cssCodeSplit: false,
    rollupOptions: {
      output: {
        assetFileNames: (info) =>
          info.names.some((n) => n.endsWith('.css')) ? 'assets/app-[hash][extname]' : 'assets/[name]-[hash][extname]',
      },
    },
  },
});
