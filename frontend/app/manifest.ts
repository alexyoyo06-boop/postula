import type { MetadataRoute } from "next";

export default function manifest(): MetadataRoute.Manifest {
  return {
    name: "Postula — tus candidaturas",
    short_name: "Postula",
    description: "Tu búsqueda de empleo, al día: candidaturas, estados, recordatorios y estadísticas.",
    lang: "es",
    start_url: "/",
    scope: "/",
    display: "standalone",
    orientation: "portrait",
    background_color: "#ffffff",
    theme_color: "#0c0c0d",
    categories: ["productivity", "business"],
    // Postula aparece en el menú "Compartir" del móvil (Android, con la app instalada)
    share_target: {
      action: "/compartir",
      method: "GET",
      params: { title: "title", text: "text", url: "url" },
    },
    icons: [
      { src: "/icons/icon-192.png", sizes: "192x192", type: "image/png" },
      { src: "/icons/icon-512.png", sizes: "512x512", type: "image/png" },
      { src: "/icons/icon-maskable-512.png", sizes: "512x512", type: "image/png", purpose: "maskable" },
    ],
    shortcuts: [
      { name: "Nueva candidatura", url: "/nueva", icons: [{ src: "/icons/icon-192.png", sizes: "192x192" }] },
      { name: "Buscar ofertas", url: "/buscar", icons: [{ src: "/icons/icon-192.png", sizes: "192x192" }] },
    ],
  };
}
