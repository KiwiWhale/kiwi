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
    'philosophy',
    'why',
    'getting-started',
    category('Commands', ['commands', 'text-commands', 'components', 'interactive', 'guards', 'errors', 'translations']),
    category('Forms', ['forms', 'variables']),
    category('State', ['panels', 'scheduling', 'store', 'settings']),
    category('Discord', ['objects', 'messages', 'events', 'forum', 'actions', 'cache', 'search']),
    category('Application', ['application', 'configuration', 'plugins', 'scaling']),
    category('Modules', ['database', 'exposed', 'voice', 'music', 'workers']),
    category('Tools', ['testing', 'devtools', 'intellij']),
    category('Reference', ['annotations', 'upgrading', 'troubleshooting', 'limitations']),
  ],
};

export default sidebars;
