import { createMDX } from "fumadocs-mdx/next";

const withMDX = createMDX();

// GitHub Pages serves the site under /<repository>, so the deploy workflow sets BASE_PATH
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
