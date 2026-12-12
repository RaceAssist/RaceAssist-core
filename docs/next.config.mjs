import { createMDX } from "fumadocs-mdx/next";

const withMDX = createMDX();

// Set BASE_PATH only when the site is served under a sub-path; race-assist.plugin.morino.party serves it at the root
const basePath = process.env.BASE_PATH || "";

/** @type {import('next').NextConfig} */
const config = {
    reactStrictMode: true,
    output: "export",
    trailingSlash: true,
    basePath,
    // The search dialog fetches its index by URL, which next/link does not prefix, so it reads the base path from here
    env: {
        NEXT_PUBLIC_BASE_PATH: basePath,
    },
    images: {
        unoptimized: true,
    },
};

export default withMDX(config);
