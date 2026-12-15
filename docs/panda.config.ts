import { createPreset, stone } from "@morinoparty/chlorophyll-react/preset";
import { defineConfig, defineGlobalStyles } from "@pandacss/dev";
import type { Preset } from "@pandacss/types";

// chlorophyll のプリセットからデザイントークン (CSS 変数) だけを使う
// コンポーネントは fumadocs-ui のものを使うため、レシピは出力しない
const chlorophyll = createPreset({ brandColor: "umi", grayColor: stone, radius: "md" });
const preset: Preset = {
    ...chlorophyll,
    theme: {
        ...chlorophyll.theme,
        extend: Object.fromEntries(
            Object.entries(chlorophyll.theme?.extend ?? {}).filter(
                ([key]) => key !== "recipes" && key !== "slotRecipes",
            ),
        ),
    },
};

// colorPalette.* (--mpc-colors-color-palette-*) を umi (青) に向ける。RaceAssist のドキュメントは青を基調にする
const globalCss = defineGlobalStyles({
    ":root": {
        colorPalette: "umi",
    },
});

export default defineConfig({
    // リセット CSS は Tailwind (fumadocs-ui) 側のものを使う
    preflight: false,
    // ユーティリティは使わないため、ソースを走査しない
    include: [],
    // CSS 変数名を --mpc-colors-mori-* にする
    prefix: "mpc",
    presets: [preset],
    globalCss,
    outdir: "styled-system",
});
