import type { SidebarsConfig } from '@docusaurus/plugin-content-docs';

const sidebars: SidebarsConfig = {
  docs: [
    'intro',
    'getting-started',
    { type: 'category', label: 'Application', collapsed: false, items: ['application', 'configuration', 'scheduling'] },
    {
      type: 'category',
      label: 'Discord',
      collapsed: false,
      items: ['commands', 'components', 'messages', 'events', 'guards'],
    },
    'testing',
    'plugins',
    'limitations',
  ],
};

export default sidebars;
