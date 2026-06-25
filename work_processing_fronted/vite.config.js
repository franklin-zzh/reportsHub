import { fileURLToPath, URL } from 'node:url'
import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import vueDevTools from 'vite-plugin-vue-devtools'

// https://vite.dev/config/
export default defineConfig(({ command, mode }) => {
  const isProduction = mode === 'production'
  
  return {
    plugins: [
      vue(),
      // 只在开发环境启用vue开发工具
      !isProduction && vueDevTools(),
    ].filter(Boolean),
    
    resolve: {
      alias: {
        '@': fileURLToPath(new URL('./src', import.meta.url))
      },
    },
    
    // 开发服务器配置
    server: {
      port: 12500,
      open: true,
      cors: true,
    },
    
    // 构建配置
    build: {
      // 输出目录
      outDir: 'dist',
      
      // 构建后是否生成 source map
      sourcemap: !isProduction,
      
      // 启用/禁用 CSS 代码分割
      cssCodeSplit: true,
      
      // 构建后是否生成报告文件
      reportCompressedSize: true,
      
      // chunk 大小警告的限制（以 kbs 为单位）
      chunkSizeWarningLimit: 1000,
      
      // rollup 配置
      rollupOptions: {
        output: {
          // 手动分块策略
          manualChunks: {
            // 将 Vue 相关依赖打包到单独的 chunk
            'vue-vendor': ['vue'],
            // 将 Element Plus 打包到单独的 chunk
            'element-plus-vendor': ['element-plus'],
            // 将 WebSocket 相关依赖打包到单独的 chunk
            'websocket-vendor': ['@stomp/stompjs', 'sockjs-client'],
          },
        },
      },
      
      // 压缩配置
      minify: isProduction ? 'terser' : false,
      terserOptions: isProduction ? {
        compress: {
          // 生产环境移除 console.log
          drop_console: true,
          drop_debugger: true,
        },
      } : {},
    },
    
    // CSS 预处理器配置
    css: {
      preprocessorOptions: {
        scss: {
          additionalData: `@charset "UTF-8";`,
        },
      },
    },
    
    // 环境变量配置
    define: {
      __APP_VERSION__: JSON.stringify(process.env.npm_package_version || '1.0.0'),
      __BUILD_TIME__: JSON.stringify(new Date().toISOString()),
    },
  }
})
