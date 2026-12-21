import type { Metadata } from "next";
import Link from "next/link";
import { SiteHeader } from "@/components/layout/SiteHeader";
import { LINE_RELEASE } from "@/lib/release";

export const metadata: Metadata = {
  title: "Privacy & Permissions",
  description:
    "How Line handles runtime Android permissions, on-device call screening, contact posters, and update checks.",
  alternates: {
    canonical: "/privacy",
  },
};

export default function PrivacyPage() {
  return (
    <>
      <SiteHeader isSubpage />

      <main className="mx-auto max-w-3xl px-5 pb-20 pt-28 sm:px-8 sm:pb-24 sm:pt-32">
        <h1 className="font-editorial text-[clamp(2.2rem,4.5vw,3.4rem)] font-normal leading-[1.02] tracking-[-0.03em] text-[#F7EFF6]">
          Privacy and permissions
        </h1>
        <p className="mt-4 max-w-[58ch] text-base leading-relaxed text-[#B8A5B8]">
          Line is a native Android dialer built directly on system telephony and contacts providers without user accounts or third-party analytics.
        </p>

        <section className="mt-10 border-t border-white/[0.09] pt-8">
          <h2 className="text-base font-semibold text-[#F7EFF6]">Device data</h2>
          <ul className="mt-4 space-y-3 text-base leading-relaxed text-[#B8A5B8]">
            <li>
              <strong className="font-medium text-[#F7EFF6]">Call history and contacts</strong> are queried from Android&apos;s CallLog.Calls and ContactsContract providers after you grant permissions. Data remains on your device.
            </li>
            <li>
              <strong className="font-medium text-[#F7EFF6]">Contact posters, preferences, reminders, and blocklists</strong> are stored locally. Blocked numbers sync with Android&apos;s BlockedNumberContract when supported by the system.
            </li>
            <li>
              <strong className="font-medium text-[#F7EFF6]">On-device call screening</strong> evaluates trusted contacts, blocked numbers, and local rules without transmitting numbers to external spam servers by default.
            </li>
          </ul>
        </section>

        <section className="mt-10 border-t border-white/[0.09] pt-8">
          <h2 className="text-base font-semibold text-[#F7EFF6]">Network activity</h2>
          <p className="mt-3 text-base leading-relaxed text-[#B8A5B8]">
            When you check for updates inside Settings, Line queries api.github.com/repos/santjsx/Line/releases/latest over HTTPS and verifies SHA-256 and package signing digests before installing a release APK. No call logs or contacts leave your device.
          </p>
        </section>

        <section className="mt-10 border-t border-white/[0.09] pt-8">
          <h2 className="text-base font-semibold text-[#F7EFF6]">Third-party notices</h2>
          <p className="mt-3 text-base leading-relaxed text-[#B8A5B8]">
            Permissive open-source dependencies and font licenses are listed in{" "}
            <a
              href={LINE_RELEASE.noticesUrl}
              target="_blank"
              rel="noopener noreferrer"
              className="link-quiet text-[#F7EFF6] underline decoration-[#FFD29C]/60 underline-offset-4 hover:decoration-[#FFD29C]"
            >
              THIRD_PARTY_NOTICES.md
            </a>
            .
          </p>
        </section>

        <div className="mt-12 border-t border-white/[0.09] pt-6">
          <Link
            href="/"
            className="link-quiet inline-flex min-h-11 items-center text-sm font-medium text-[#FFD29C] hover:text-[#F7EFF6]"
          >
            Return to Line overview
          </Link>
        </div>
      </main>
    </>
  );
}
