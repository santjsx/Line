import {
  KeypadIcon,
  PosterIcon,
  ShieldVerifiedIcon,
  SimIcon,
} from "@/components/icons/LineSignatureIcons";

const ESSENTIALS = [
  {
    icon: PosterIcon,
    tint: "text-[#EB85B8]",
    title: "Custom contact posters",
    detail:
      "Design photo or gradient call screens per contact with automatic contrast checks so every control stays legible.",
  },
  {
    icon: SimIcon,
    tint: "text-[#FFD29C]",
    title: "Dual-SIM routing and carrier clarity",
    detail:
      "Pick your active line right from the keypad, save preferred SIMs per contact, and recognize supported carriers at a glance.",
  },
  {
    icon: KeypadIcon,
    tint: "text-[#B5A0E8]",
    title: "Fast Unicode T9 and contact saving",
    detail:
      "Pin frequent callers, scrub A to Z contacts, and add unsaved numbers directly to new or existing contacts with custom labels.",
  },
  {
    icon: ShieldVerifiedIcon,
    tint: "text-[#79CBB4]",
    title: "On-device call screening",
    detail:
      "Filter unwanted callers locally with trusted contacts, custom rules, and Android's system blocklist without remote uploads.",
  },
];

export function EssentialsSection() {
  return (
    <section
      id="essentials"
      aria-labelledby="essentials-heading"
      className="border-b border-white/[0.08] bg-[#141019] py-20 sm:py-28"
    >
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
        <div className="grid gap-10 lg:grid-cols-[0.82fr_1.18fr] lg:gap-16">
          <div>
            <h2
              id="essentials-heading"
              className="text-balance text-[clamp(1.875rem,3.2vw,2.75rem)] font-semibold leading-[1.08] tracking-[-0.03em] text-[#F7EFF6]"
            >
              Built on native Android telecom.
            </h2>
            <p className="mt-4 max-w-[38ch] text-pretty text-base text-[#B8A5B8]">
              Quiet dark utility when you need to reach someone fast. No accounts, no feeds, and no third-party telemetry.
            </p>
          </div>

          <ul className="divide-y divide-white/[0.09] border-y border-white/[0.09]">
            {ESSENTIALS.map((item) => {
              const Icon = item.icon;
              return (
                <li
                  key={item.title}
                  className="grid gap-3 py-7 sm:grid-cols-[2.25rem_1fr] sm:items-start sm:gap-5"
                >
                  <span
                    className={`inline-flex h-9 w-9 items-center justify-center rounded-xl bg-[#1C1622] ring-1 ring-white/10 ${item.tint}`}
                  >
                    <Icon className="h-[18px] w-[18px]" />
                  </span>
                  <div>
                    <h3 className="text-base font-semibold tracking-[-0.01em] text-[#F7EFF6]">
                      {item.title}
                    </h3>
                    <p className="mt-1.5 max-w-[54ch] text-sm leading-relaxed text-[#B8A5B8]">
                      {item.detail}
                    </p>
                  </div>
                </li>
              );
            })}
          </ul>
        </div>
      </div>
    </section>
  );
}
