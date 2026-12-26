import type * as Preset from '@docusaurus/preset-classic';
import type { Config } from '@docusaurus/types';
import { themes } from 'prism-react-renderer';

const repository = 'https://github.com/KiwiWhale/kiwi';
const korean = process.env.DOCUSAURUS_CURRENT_LOCALE === 'ko';

const config: Config = {
  title: 'kiwi',
  tagline: korean ? '디스코드 봇을 간단하게.' : 'Discord bots, made simple.',
  favicon: 'img/logo.svg',
  url: 'https://kiwiwhale.github.io',
  baseUrl: '/kiwi/',
  organizationName: 'KiwiWhale',
  projectName: 'kiwi',
  onBrokenLinks: 'throw',
  i18n: {
    defaultLocale: 'en',
    locales: ['en', 'ko'],
    localeConfigs: { en: { label: 'English' }, ko: { label: '한국어' } },
  },
  presets: [
    [
      'classic',
      {
        docs: { sidebarPath: './sidebars.ts', editUrl: `${repository}/tree/main/website/` },
        blog: false,
        theme: { customCss: './src/css/custom.css' },
      } satisfies Preset.Options,
    ],
  ],
  themeConfig: {
    image: 'img/social-preview.png',
    colorMode: { defaultMode: 'dark', respectPrefersColorScheme: true },
    navbar: {
      title: 'kiwi',
      logo: { alt: 'kiwi logo', src: 'img/logo.svg' },
      items: [
        { type: 'docSidebar', sidebarId: 'docs', position: 'left', label: 'Docs' },
        { type: 'localeDropdown', position: 'right' },
        { href: repository, label: 'GitHub', position: 'right' },
      ],
    },
    footer: {
      style: 'dark',
      links: [
        { label: 'Maven Central', href: 'https://central.sonatype.com/namespace/io.github.kiwiwhale.kiwi' },
        { label: 'GitHub', href: repository },
      ],
      copyright: 'kiwi · Apache-2.0 · © 2026 mrjimin and KiwiWhale contributors · Not affiliated with Discord.',
    },
    prism: {
      theme: themes.github,
      darkTheme: themes.vsDark,
      additionalLanguages: ['kotlin', 'properties', 'bash'],
    },
  } satisfies Preset.ThemeConfig,
};

export default config;
