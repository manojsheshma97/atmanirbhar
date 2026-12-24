import type { NextConfig } from "next";

const config: NextConfig = {
  poweredByHeader: false,
  turbopack: { root: __dirname },
  // The browser only talks to this site, so the sign-in cookie stays on one address.
  rewrites: async () => [
    { source: "/api/:path*", destination: `${process.env.SERVER_URL ?? "http://127.0.0.1:8085"}/api/:path*` },
  ],
  headers: async () => [
    {
      source: "/:path*",
      headers: [
        { key: "X-Frame-Options", value: "DENY" },
        { key: "X-Content-Type-Options", value: "nosniff" },
        { key: "Referrer-Policy", value: "same-origin" },
      ],
    },
  ],
};

export default config;
