import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // imagen Docker pequeña: solo lo necesario para "node server.js"
  output: "standalone",
  cacheComponents: true,
  partialPrefetching: true,
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
