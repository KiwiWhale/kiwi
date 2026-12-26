import type { SidebarsConfig } from '@docusaurus/plugin-content-docs';

const category = (label: string, items: string[]) => ({
  type: 'category' as const,
  label,
  collapsed: false,
  items,
});

const sidebars: SidebarsConfig = {
  docs: [
    'intro',
    'getting-started',
    category('Core', ['application', 'configuration', 'scheduling', 'store', 'plugins']),
    category('Discord', ['commands', 'components', 'interactive', 'messages', 'events', 'cache', 'guards', 'errors', 'translations', 'actions']),
    category('Modules', ['database', 'voice']),
    category('Tools', ['testing']),
    category('Reference', ['annotations', 'troubleshooting', 'limitations']),
  ],
};

export default sidebars;
