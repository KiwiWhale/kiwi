import type * as Preset from '@docusaurus/preset-classic';
import type { Config } from '@docusaurus/types';
import { themes } from 'prism-react-renderer';

const config: Config = {
  title: 'kiwi',
  tagline: 'Discord bots, made simple.',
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
        docs: {
          sidebarPath: './sidebars.ts',
          editUrl: 'https://github.com/KiwiWhale/kiwi/tree/main/website/',
        },
        blog: false,
        theme: { customCss: './src/css/custom.css' },
      } satisfies Preset.Options,
    ],
  ],
  themeConfig: {
    image: 'img/banner.svg',
    colorMode: { respectPrefersColorScheme: true },
    navbar: {
      title: 'kiwi',
      logo: { alt: 'kiwi', src: 'img/logo.svg' },
      items: [
        { type: 'docSidebar', sidebarId: 'docs', position: 'left', label: 'Docs' },
        { type: 'localeDropdown', position: 'right' },
        { href: 'https://github.com/KiwiWhale/kiwi', label: 'GitHub', position: 'right' },
      ],
    },
    footer: {
      style: 'dark',
      copyright: 'Copyright © 2026 mrjimin and KiwiWhale contributors. Apache License 2.0.',
    },
    prism: {
      theme: themes.github,
      darkTheme: themes.dracula,
      additionalLanguages: ['kotlin', 'properties', 'bash'],
    },
  } satisfies Preset.ThemeConfig,
};

export default config;
