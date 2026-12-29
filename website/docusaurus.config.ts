import type * as Preset from '@docusaurus/preset-classic';
import type {Config} from '@docusaurus/types';
import type {PrismTheme} from 'prism-react-renderer';
import {version} from './package.json';

const codeTheme: PrismTheme = {
  plain: { color: '#e4efd8', backgroundColor: 'var(--kw-code)' },
  styles: [
    { types: ['comment'], style: { color: '#7fa198', fontStyle: 'italic' } },
    { types: ['keyword', 'boolean'], style: { color: '#9bd33f' } },
    { types: ['string', 'char', 'attr-value'], style: { color: '#e8b45a' } },
    { types: ['number', 'constant'], style: { color: '#f29e74' } },
    { types: ['annotation', 'builtin'], style: { color: '#7fd8c0' } },
    { types: ['function', 'attr-name'], style: { color: '#a9d6f5' } },
    { types: ['punctuation', 'operator'], style: { color: '#9dbab1' } },
  ],
};

const repository = 'https://github.com/KiwiWhale/kiwi';
const korean = process.env.DOCUSAURUS_CURRENT_LOCALE === 'ko';
const maven = 'https://central.sonatype.com/namespace/io.github.kiwiwhale.kiwi';
const plugin = 'https://plugins.jetbrains.com/plugin/37965-kiwi-bot-framework';
/** The invite link of the project's Discord server. The navbar shows Community once this is filled in. */
const community = '';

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
  customFields: { version },
  themes: [
    [
      '@easyops-cn/docusaurus-search-local',
      { hashed: true, language: ['en', 'ko'], indexBlog: false, highlightSearchTermsOnTargetPage: true },
    ],
  ],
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
    colorMode: { respectPrefersColorScheme: true },
    navbar: {
      title: 'kiwi',
      logo: { alt: 'kiwi logo', src: 'img/logo.svg' },
      items: [
        { type: 'docSidebar', sidebarId: 'docs', position: 'left', label: 'Docs' },
        { to: '/docs/why', position: 'left', label: 'Why kiwi' },
        { to: '/examples', position: 'left', label: 'Examples' },
        {
          type: 'dropdown',
          position: 'right',
          label: `v${version}`,
          items: [
            { label: 'Changelog', href: `${repository}/blob/main/CHANGELOG.md` },
            { label: 'Upgrading', to: '/docs/upgrading' },
            { label: 'Maven Central', href: maven },
            { label: 'IntelliJ plugin', href: plugin },
          ],
        },
        ...(community ? [{ href: community, label: 'Community', position: 'right' as const }] : []),
        { type: 'localeDropdown', position: 'right' },
        { href: repository, label: 'GitHub', position: 'right' },
      ],
    },
    footer: {
      style: 'dark',
      links: [
        { label: 'Maven Central', href: maven },
        { label: 'IntelliJ plugin', href: plugin },
        { label: 'GitHub', href: repository },
      ],
      copyright: korean
        ? 'Apache License 2.0. © 2026 mrjimin, KiwiWhale 기여자. Discord와 관련 없는 프로젝트입니다.'
        : 'Apache License 2.0. © 2026 mrjimin and KiwiWhale contributors. Not affiliated with Discord.',
    },
    prism: {
      theme: codeTheme,
      darkTheme: codeTheme,
      additionalLanguages: ['kotlin', 'properties', 'bash'],
    },
  } satisfies Preset.ThemeConfig,
};

export default config;
