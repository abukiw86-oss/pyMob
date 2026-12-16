import localFont from "next/font/local";
import "./globals.css";

// The exact IBM Plex faces the Android app embeds (res/font) — vendored here
// so builds never depend on Google Fonts being reachable.
const sans = localFont({
  src: [
    { path: "./fonts/ibm_plex_sans_regular.ttf", weight: "400", style: "normal" },
    { path: "./fonts/ibm_plex_sans_medium.ttf", weight: "500", style: "normal" },
    { path: "./fonts/ibm_plex_sans_semibold.ttf", weight: "600", style: "normal" },
  ],
  variable: "--font-sans",
  display: "swap",
});

const mono = localFont({
  src: [
    { path: "./fonts/ibm_plex_mono_regular.ttf", weight: "400", style: "normal" },
    { path: "./fonts/ibm_plex_mono_medium.ttf", weight: "500", style: "normal" },
    { path: "./fonts/ibm_plex_mono_semibold.ttf", weight: "600", style: "normal" },
  ],
  variable: "--font-mono",
  display: "swap",
});

const REPO = "https://github.com/abukiw86-oss/pyMob";

export const metadata = {
  metadataBase: new URL(REPO),
  title: "PyMob — Offline Python IDE for Android",
  description:
    "PyMob runs Python 3.11 with the CS1 teaching stack (cs1robots, cs1graphics, cs1media, easygui) and 40+ robot worlds on your phone — no laptop, no internet. Download the signed APK for your device.",
  keywords: [
    "Python",
    "Android",
    "IDE",
    "CS1",
    "cs1robots",
    "Chaquopy",
    "offline",
    "mobile IDE",
  ],
  openGraph: {
    title: "PyMob — Offline Python IDE for Android",
    description:
      "Write, run and debug CS1 Python assignments on a phone. Python 3.11, robot worlds, fully offline.",
    url: REPO,
    siteName: "PyMob",
    type: "website",
  },
  twitter: {
    card: "summary_large_image",
    title: "PyMob — Offline Python IDE for Android",
    description:
      "Write, run and debug CS1 Python assignments on a phone. Python 3.11, robot worlds, fully offline.",
  },
};

export default function RootLayout({ children }) {
  return (
    <html lang="en" className={`${sans.variable} ${mono.variable}`}>
      <body>{children}</body>
    </html>
  );
}
