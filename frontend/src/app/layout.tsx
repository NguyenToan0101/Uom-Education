import type { Metadata, Viewport } from "next";
import { Baloo_2, Be_Vietnam_Pro } from "next/font/google";
import "./globals.css";

const kid = Baloo_2({ subsets: ["latin", "vietnamese"], weight: ["500", "600", "700", "800"], variable: "--font-kid" });
const adult = Be_Vietnam_Pro({ subsets: ["latin", "vietnamese"], weight: ["400", "500", "600", "700"], variable: "--font-adult" });

export const metadata: Metadata = {
  title: { default: "Ươm – học vui mỗi ngày", template: "%s · Ươm" },
  description: "Nền tảng học tập cho học sinh tiểu học, bám sát Chương trình GDPT 2018.",
};

export const viewport: Viewport = { width: "device-width", initialScale: 1, themeColor: "#1fb35c" };

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="vi" className={`${kid.variable} ${adult.variable}`}>
      <body>{children}</body>
    </html>
  );
}
