/**
 * RaceAssist logo: the avatar of the RaceAssist GitHub organization (public/icon.png).
 */
export function Logo({ className }: { className?: string }) {
    return <img src={`${import.meta.env.BASE_URL}icon.png`} alt="" aria-hidden="true" className={className} />;
}
