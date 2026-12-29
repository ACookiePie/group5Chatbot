<script setup>
import authHerbs from '@/assets/auth-herbs.jpg'
</script>

<template>
  <main class="auth-shell">
    <section class="auth-visual" aria-label="中医药文化背景">
      <img :src="authHerbs" alt="中药铺中正在称量干燥药材的药师" />
      <div class="visual-overlay"></div>
      <div class="visual-brand">
        <span class="brand-seal">问</span>
        <span>中医药知识问答</span>
      </div>
      <div class="visual-copy">
        <p class="visual-eyebrow">识本草 · 问岐黄</p>
        <h1>让每一次提问<br />都有典可循</h1>
        <p class="visual-subtitle">以已审核的中医药知识为据，连接传统智慧与日常问答。</p>
      </div>
      <a
        class="photo-credit"
        href="https://commons.wikimedia.org/wiki/File:2012-06-07_weighing_the_dried_herbs_at_an_Chinese_medicine_shop_at_Kinmen.jpg"
        target="_blank"
        rel="noreferrer"
      >
        Photo: tomscoffin · CC BY 2.0
      </a>
    </section>

    <section class="auth-form-zone">
      <div class="mobile-brand">
        <span class="brand-seal">问</span>
        <div>
          <strong>中医药知识问答</strong>
          <span>识本草 · 问岐黄</span>
        </div>
      </div>
      <div class="form-wrap">
        <slot />
      </div>
      <p class="auth-footnote">group5Chatbot · 生产实习项目</p>
    </section>
  </main>
</template>

<style scoped>
.auth-shell {
  display: grid;
  min-height: 100vh;
  grid-template-columns: minmax(420px, 46%) minmax(0, 1fr);
  background: var(--surface);
}

.auth-visual {
  position: relative;
  min-height: 100vh;
  overflow: hidden;
  color: var(--on-brand);
  background: var(--auth-visual-bg);
}

.auth-visual img {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  object-fit: cover;
  object-position: 42% center;
}

.visual-overlay {
  position: absolute;
  inset: 0;
  background: var(--auth-overlay);
}

.visual-brand {
  position: absolute;
  z-index: 1;
  top: 38px;
  left: 42px;
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 14px;
  font-weight: 700;
  letter-spacing: 0.05em;
}

.brand-seal {
  display: inline-grid;
  width: 36px;
  height: 36px;
  place-items: center;
  color: var(--on-brand);
  background: var(--accent);
  border: 1px solid var(--on-brand-border);
  border-radius: 4px;
  font-family: var(--font-serif);
  font-size: 20px;
  font-weight: 700;
}

.visual-copy {
  position: absolute;
  z-index: 1;
  right: 44px;
  bottom: 94px;
  left: 42px;
  max-width: 560px;
}

.visual-eyebrow {
  margin-bottom: 14px;
  color: var(--accent-soft);
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.2em;
}

.visual-copy h1 {
  font-family: var(--font-serif);
  font-size: clamp(40px, 5vw, 64px);
  font-weight: 700;
  line-height: 1.2;
  letter-spacing: 0;
}

.visual-subtitle {
  max-width: 470px;
  margin-top: 20px;
  color: var(--on-brand-muted);
  font-size: 15px;
  line-height: 1.8;
}

.photo-credit {
  position: absolute;
  z-index: 1;
  right: 26px;
  bottom: 22px;
  color: var(--on-brand-subtle);
  font-size: 11px;
}

.photo-credit:hover {
  color: var(--on-brand-strong);
}

.auth-form-zone {
  display: flex;
  min-height: 100vh;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 48px;
  background: var(--surface);
}

.form-wrap {
  width: min(100%, 420px);
}

.mobile-brand {
  display: none;
}

.auth-footnote {
  position: absolute;
  bottom: 24px;
  color: var(--muted);
  font-size: 12px;
}

@media (max-width: 920px) {
  .auth-shell {
    display: block;
    background: var(--paper);
  }

  .auth-visual {
    min-height: 210px;
    height: 210px;
  }

  .visual-overlay {
    background: var(--auth-overlay-mobile);
  }

  .visual-brand,
  .photo-credit {
    display: none;
  }

  .visual-copy {
    right: 24px;
    bottom: 28px;
    left: 24px;
  }

  .visual-eyebrow {
    margin-bottom: 8px;
  }

  .visual-copy h1 {
    font-size: 32px;
  }

  .visual-subtitle {
    display: none;
  }

  .auth-form-zone {
    min-height: calc(100vh - 210px);
    justify-content: flex-start;
    padding: 32px 22px 64px;
    background: var(--paper);
  }

  .mobile-brand {
    display: flex;
    width: min(100%, 420px);
    align-items: center;
    gap: 11px;
    margin-bottom: 26px;
  }

  .mobile-brand strong,
  .mobile-brand div span {
    display: block;
  }

  .mobile-brand strong {
    color: var(--ink);
    font-family: var(--font-serif);
    font-size: 18px;
  }

  .mobile-brand div span {
    margin-top: 2px;
    color: var(--muted);
    font-size: 12px;
  }

  .auth-footnote {
    position: static;
    margin-top: 34px;
  }
}

@media (max-width: 520px) {
  .auth-visual {
    min-height: 170px;
    height: 170px;
  }

  .visual-copy {
    bottom: 20px;
  }

  .visual-copy h1 {
    font-size: 28px;
  }

  .auth-form-zone {
    min-height: calc(100vh - 170px);
    padding-top: 26px;
  }
}
</style>
