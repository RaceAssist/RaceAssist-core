import type { BaseLayoutProps } from "@/components/layout/shared";
import { Logo } from "@/components/logo";

export function baseOptions(): BaseLayoutProps {
    return {
        nav: {
            title: (
                <div className="flex items-center gap-2">
                    <Logo className="size-6" />
                    <span className="text-lg font-bold">RaceAssist</span>
                </div>
            ),
            transparentMode: "top",
        },
        themeSwitch: {
            enabled: false,
        },
        githubUrl: "https://github.com/morinoparty/RaceAssist-core",
    };
}
