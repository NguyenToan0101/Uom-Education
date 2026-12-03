import type { Config } from "tailwindcss";

export default {
  content: ["./src/**/*.{ts,tsx}"],
  theme: {
    extend: {
      colors: {
        // Xanh mầm non – màu thương hiệu "Ươm"
        brand: {
          50: "#effdf3", 100: "#d8f9e2", 200: "#b3f1c7", 300: "#7de3a3", 400: "#41cc79",
          500: "#1fb35c", 600: "#13914a", 700: "#12723e", 800: "#145a35", 900: "#124a2e",
        },
        sun: { 100: "#fff4c2", 200: "#ffe98a", 300: "#ffd84d", 400: "#ffc21f", 500: "#f5a300" },
        berry: { 100: "#ffe3ec", 300: "#ff9bb8", 500: "#f2477a" },
        sky2: { 100: "#e0f2ff", 300: "#8fd0ff", 500: "#2b9cf0" },
        ink: "#24313f",
      },
      fontFamily: {
        kid: ["var(--font-kid)", "system-ui", "sans-serif"],
        adult: ["var(--font-adult)", "system-ui", "sans-serif"],
      },
      boxShadow: {
        pop: "0 6px 0 0 rgba(0,0,0,0.12)",
        card: "0 1px 2px rgba(16,24,40,.06), 0 1px 3px rgba(16,24,40,.1)",
      },
      keyframes: {
        pop: { "0%": { transform: "scale(.8)", opacity: "0" }, "60%": { transform: "scale(1.08)" }, "100%": { transform: "scale(1)", opacity: "1" } },
        wiggle: { "0%,100%": { transform: "rotate(-3deg)" }, "50%": { transform: "rotate(3deg)" } },
        floaty: { "0%,100%": { transform: "translateY(0)" }, "50%": { transform: "translateY(-6px)" } },
      },
      animation: { pop: "pop .35s ease-out both", wiggle: "wiggle .4s ease-in-out 2", floaty: "floaty 3s ease-in-out infinite" },
    },
  },
  plugins: [],
} satisfies Config;
