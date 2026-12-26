import type { SidebarsConfig } from '@docusaurus/plugin-content-docs';

const sidebars: SidebarsConfig = {
  docs: [
    'intro',
    'getting-started',
    { type: 'category', label: 'Application', collapsed: false, items: ['application', 'configuration', 'scheduling', 'store', 'database'] },
    {
      type: 'category',
      label: 'Discord',
      collapsed: false,
      items: ['commands', 'components', 'interactive', 'messages', 'events', 'cache', 'guards', 'actions', 'voice'],
    },
    'testing',
    'plugins',
    'limitations',
  ],
};

export default sidebars;
