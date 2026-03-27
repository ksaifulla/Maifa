/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        mafia: {
          red: '#dc2626',
          dark: '#7f1d1d'
        },
        town: {
          blue: '#3b82f6',
          light: '#dbeafe'
        }
      }
    },
  },
  plugins: [],
}
