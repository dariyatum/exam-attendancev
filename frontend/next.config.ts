import type { NextConfig } from "next";

const backend = process.env.BACKEND_URL || "http://localhost:8081";

const nextConfig: NextConfig = {
  // The browser only talks to Next.js; /api/* is forwarded to the Spring Boot backend.
  // One origin means no CORS and a single https link works for phones.
  async rewrites() {
    return [{ source: "/api/:path*", destination: `${backend}/api/:path*` }];
  },
  poweredByHeader: false,
};

export default nextConfig;
