/**
 * Placeholder logo shown next to the site title until RaceAssist has its own (same design as app/icon.svg).
 * Drawn inline so that it needs no URL and works under any base path.
 */
export function Logo({ className }: { className?: string }) {
    return (
        <svg viewBox="0 0 32 32" aria-hidden="true" className={className}>
            <rect width="32" height="32" rx="7" fill="var(--mpc-colors-color-palette-11)" />
            <text
                x="16"
                y="21.5"
                fill="var(--mpc-colors-color-palette-contrast)"
                fontFamily="system-ui, sans-serif"
                fontSize="14"
                fontWeight="700"
                textAnchor="middle"
            >
                RA
            </text>
        </svg>
    );
}
