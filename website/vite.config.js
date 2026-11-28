import { defineConfig } from 'vite'

export default defineConfig({
  build: {
    // Inlined fonts keep the separate file preview independent of the browser's file-origin policy.
    assetsInlineLimit: 85_000,
  },
})
