import type {SidebarsConfig} from '@docusaurus/plugin-content-docs';

const category = (label: string, items: string[]) => ({
  type: 'category' as const,
  label,
  collapsed: false,
  items,
});

const sidebars: SidebarsConfig = {
  docs: [
    'intro',
    'why',
    'getting-started',
    category('Core', ['application', 'configuration', 'scheduling', 'store', 'plugins']),
    category('Discord', ['commands', 'objects', 'forum', 'text-commands', 'components', 'interactive', 'forms', 'panels', 'messages', 'events', 'cache', 'search', 'guards', 'settings', 'errors', 'translations', 'actions']),
    category('Modules', ['database', 'exposed', 'voice', 'music', 'workers']),
    category('Tools', ['testing']),
    category('Reference', ['annotations', 'upgrading', 'troubleshooting', 'limitations']),
  ],
};

export default sidebars;
