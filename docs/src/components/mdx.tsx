import defaultMdxComponents from "fumadocs-ui/mdx";
import type { MDXComponents } from "mdx/types";
import type { ComponentProps } from "react";

import { Mermaid } from "./mdx/mermaid";

/**
 * 本文のリンク。Dokka (public/dokka) はルーターのページではない静的ファイルのため、
 * ルーターを通さない通常のリンクにし、base を付ける (ルーターを通すと末尾にスラッシュが付き、ドキュメントの 404 になる)
 */
function Anchor(props: ComponentProps<"a">) {
    if (props.href?.startsWith("/dokka/")) {
        return <a {...props} href={`${import.meta.env.BASE_URL}${props.href.slice(1)}`} />;
    }
    return <defaultMdxComponents.a {...props} />;
}

export function getMDXComponents(components?: MDXComponents) {
    return {
        ...defaultMdxComponents,
        a: Anchor,
        Mermaid,
        ...components,
    } satisfies MDXComponents;
}

export const useMDXComponents = getMDXComponents;

declare global {
    type MDXProvidedComponents = ReturnType<typeof getMDXComponents>;
}
