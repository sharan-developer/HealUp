import { defineConfig } from "vite";
import { brand } from "./src/config/appConfig";
import react from "@vitejs/plugin-react";
import tailwind from "@tailwindcss/vite";
export default defineConfig({
  plugins: [
    react(),
    tailwind(),
    {
      name: "brand-metadata",
      transformIndexHtml(html) {
        const escape = (value: string) =>
          value
            .replaceAll("&", "&amp;")
            .replaceAll("<", "&lt;")
            .replaceAll('"', "&quot;");
        return html.replace(
          "<title></title>",
          () =>
            "<title>" +
            escape(brand.name + " - " + brand.tagline) +
            "</title>" +
            '<meta name="application-name" content="' +
            escape(brand.name) +
            '">' +
            '<meta name="description" content="' +
            escape(brand.hospital + " - " + brand.tagline) +
            '">',
        );
      },
    },
  ],
  build: {
    rollupOptions: {
      output: {
        manualChunks(id) {
          if (id.includes("node_modules/recharts/")) return "charts";
          if (
            id.includes("node_modules/framer-motion/") ||
            id.includes("node_modules/motion-")
          )
            return "motion";
          if (id.includes("node_modules/react-dom/")) return "react-dom";
        },
      },
    },
  },
  server: { proxy: { "/api": "http://127.0.0.1:8080" } },
});
