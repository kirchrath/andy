interface LogoProps {
  size?: number;
}

export function Logo({ size = 24 }: LogoProps) {
  return (
    <svg
      className="logo"
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.8"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <rect className="logo-surface" x="3" y="3" width="18" height="18" rx="4" />
      <path d="M7 18l5-12 5 12" />
      <path d="M9.2 13.6l2 2 3.6-3.8" />
    </svg>
  );
}
