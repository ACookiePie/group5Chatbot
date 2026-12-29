import { ref } from "vue";
const system = window.matchMedia("(prefers-color-scheme: dark)");
export const theme = ref(localStorage.getItem("theme") || "system");
function sync() {
  document.documentElement.dataset.theme =
    theme.value === "system"
      ? system.matches
        ? "dark"
        : "light"
      : theme.value;
}
export function applyTheme(value) {
  theme.value = value;
  localStorage.setItem("theme", value);
  sync();
}
system.addEventListener("change", sync);
sync();
