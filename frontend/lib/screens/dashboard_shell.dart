import 'package:flutter/material.dart';

import '../state/session_controller.dart';
import 'tabs/copilot_tab.dart';
import 'tabs/finance_logistics_tab.dart';
import 'tabs/inventory_tab.dart';
import 'tabs/orders_tab.dart';
import 'tabs/organization_tab.dart';
import 'tabs/procurement_tab.dart';
import 'tabs/products_tab.dart';
import 'tabs/shared_widgets.dart';

class DashboardShell extends StatefulWidget {
  const DashboardShell({
    super.key,
    required this.sessionController,
  });

  final SessionController sessionController;

  @override
  State<DashboardShell> createState() => _DashboardShellState();
}

class _NavItem {
  const _NavItem({
    required this.label,
    required this.icon,
    required this.selectedIcon,
  });

  final String label;
  final IconData icon;
  final IconData selectedIcon;
}

class _DashboardShellState extends State<DashboardShell> {
  static const List<_NavItem> _navItems = [
    _NavItem(
      label: 'Inventory',
      icon: Icons.inventory_2_outlined,
      selectedIcon: Icons.inventory_2,
    ),
    _NavItem(
      label: 'Products',
      icon: Icons.category_outlined,
      selectedIcon: Icons.category,
    ),
    _NavItem(
      label: 'RFQs',
      icon: Icons.request_quote_outlined,
      selectedIcon: Icons.request_quote,
    ),
    _NavItem(
      label: 'Orders',
      icon: Icons.shopping_bag_outlined,
      selectedIcon: Icons.shopping_bag,
    ),
    _NavItem(
      label: 'Finance',
      icon: Icons.account_balance_wallet_outlined,
      selectedIcon: Icons.account_balance_wallet,
    ),
    _NavItem(
      label: 'Org',
      icon: Icons.apartment_outlined,
      selectedIcon: Icons.apartment,
    ),
    _NavItem(
      label: 'AI Copilot',
      icon: Icons.auto_awesome_outlined,
      selectedIcon: Icons.auto_awesome,
    ),
  ];

  int _selectedIndex = 0;

  Future<void> _showOnboardOrganizationDialog() async {
    final formKey = GlobalKey<FormState>();
    final nameCtrl = TextEditingController();
    final emailCtrl = TextEditingController();
    final phoneCtrl = TextEditingController();
    final addressCtrl = TextEditingController();
    var buyerCap = true;
    var supplierCap = true;

    final submitted = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => StatefulBuilder(
        builder: (context, setDialogState) => AlertDialog(
          title: const Text('Onboard New Organization'),
          content: Form(
            key: formKey,
            child: SingleChildScrollView(
              child: Column(
                mainAxisSize: MainAxisSize.min,
                children: [
                  TextFormField(
                    controller: nameCtrl,
                    decoration: const InputDecoration(
                      labelText: 'Organization Name',
                    ),
                    validator: (v) =>
                        v == null || v.trim().isEmpty ? 'Required' : null,
                  ),
                  const SizedBox(height: 8),
                  TextFormField(
                    controller: emailCtrl,
                    decoration: const InputDecoration(
                      labelText: 'Business Email',
                    ),
                    validator: (v) => v == null || !v.contains('@')
                        ? 'Enter a valid email'
                        : null,
                  ),
                  const SizedBox(height: 8),
                  TextFormField(
                    controller: phoneCtrl,
                    decoration: const InputDecoration(
                      labelText: 'Phone (optional)',
                    ),
                  ),
                  const SizedBox(height: 8),
                  TextFormField(
                    controller: addressCtrl,
                    decoration: const InputDecoration(
                      labelText: 'Address (optional)',
                    ),
                  ),
                  const SizedBox(height: 8),
                  CheckboxListTile(
                    value: buyerCap,
                    title: const Text('BUYER'),
                    onChanged: (v) =>
                        setDialogState(() => buyerCap = v ?? false),
                  ),
                  CheckboxListTile(
                    value: supplierCap,
                    title: const Text('SUPPLIER'),
                    onChanged: (v) =>
                        setDialogState(() => supplierCap = v ?? false),
                  ),
                ],
              ),
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(dialogContext).pop(false),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () {
                if (formKey.currentState?.validate() ?? false) {
                  Navigator.of(dialogContext).pop(true);
                }
              },
              child: const Text('Create'),
            ),
          ],
        ),
      ),
    );

    if (submitted == true) {
      final capabilities = <String>[
        if (buyerCap) 'BUYER',
        if (supplierCap) 'SUPPLIER',
      ];
      final ok = await widget.sessionController.onboardOrganization(
        name: nameCtrl.text.trim(),
        businessEmail: emailCtrl.text.trim(),
        phone: phoneCtrl.text.trim().isEmpty ? null : phoneCtrl.text.trim(),
        address:
            addressCtrl.text.trim().isEmpty ? null : addressCtrl.text.trim(),
        capabilities: capabilities.isEmpty ? const ['BUYER'] : capabilities,
      );
      if (!mounted) return;
      if (ok) {
        showFeedback(context, 'Organization created and selected.');
      } else if (widget.sessionController.errorMessage != null) {
        showFeedback(context, widget.sessionController.errorMessage!);
      }
    }

    nameCtrl.dispose();
    emailCtrl.dispose();
    phoneCtrl.dispose();
    addressCtrl.dispose();
  }

  Widget _buildRail() {
    return LayoutBuilder(
      builder: (context, constraints) => SingleChildScrollView(
        child: ConstrainedBox(
          constraints: BoxConstraints(minHeight: constraints.maxHeight),
          child: IntrinsicHeight(
            child: NavigationRail(
              selectedIndex: _selectedIndex,
              onDestinationSelected: (i) => setState(() => _selectedIndex = i),
              labelType: NavigationRailLabelType.all,
              destinations: _navItems
                  .map(
                    (item) => NavigationRailDestination(
                      icon: Icon(item.icon),
                      selectedIcon: Icon(item.selectedIcon),
                      label: Text(item.label),
                    ),
                  )
                  .toList(),
            ),
          ),
        ),
      ),
    );
  }

  Drawer _buildDrawer() {
    return Drawer(
      child: SafeArea(
        child: ListView(
          padding: EdgeInsets.zero,
          children: [
            const DrawerHeader(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                mainAxisAlignment: MainAxisAlignment.end,
                children: [
                  Icon(Icons.hub, size: 36),
                  SizedBox(height: 8),
                  Text(
                    'TradeFlow Workspace',
                    style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold),
                  ),
                ],
              ),
            ),
            ...List.generate(
              _navItems.length,
              (index) {
                final item = _navItems[index];
                return ListTile(
                  leading: Icon(
                    _selectedIndex == index ? item.selectedIcon : item.icon,
                  ),
                  title: Text(item.label),
                  selected: _selectedIndex == index,
                  onTap: () {
                    setState(() => _selectedIndex = index);
                    Navigator.of(context).pop();
                  },
                );
              },
            ),
          ],
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: widget.sessionController,
      builder: (context, _) {
        final controller = widget.sessionController;
        final activeOrg = controller.activeOrganization;
        final isWide = MediaQuery.of(context).size.width >= 720;

        final pages = [
          InventoryTab(sessionController: controller),
          ProductsTab(sessionController: controller),
          ProcurementTab(sessionController: controller),
          OrdersTab(sessionController: controller),
          FinanceLogisticsTab(sessionController: controller),
          OrganizationTab(sessionController: controller),
          CopilotTab(sessionController: controller),
        ];

        return Scaffold(
          appBar: AppBar(
            title: const Text('TradeFlow'),
            actions: [
              if (controller.organizations.isNotEmpty)
                Padding(
                  padding: const EdgeInsets.symmetric(horizontal: 8),
                  child: DropdownButtonHideUnderline(
                    child: DropdownButton<int>(
                      value: activeOrg?.organizationId,
                      items: controller.organizations
                          .map(
                            (org) => DropdownMenuItem<int>(
                              value: org.organizationId,
                              child: Text(
                                '${org.name} (${org.membershipRole})',
                              ),
                            ),
                          )
                          .toList(),
                      onChanged: (orgId) {
                        if (orgId == null) return;
                        final match = controller.organizations.firstWhere(
                          (o) => o.organizationId == orgId,
                        );
                        controller.selectOrganization(match);
                      },
                    ),
                  ),
                ),
              IconButton(
                tooltip: 'New Organization',
                onPressed: _showOnboardOrganizationDialog,
                icon: const Icon(Icons.add_business_outlined),
              ),
              IconButton(
                tooltip: 'Sign Out',
                onPressed: controller.logout,
                icon: const Icon(Icons.logout),
              ),
            ],
          ),
          drawer: isWide ? null : _buildDrawer(),
          body: Row(
            children: [
              if (isWide) _buildRail(),
              Expanded(
                child: KeyedSubtree(
                  key: ValueKey('${activeOrg?.organizationId}-$_selectedIndex'),
                  child: pages[_selectedIndex],
                ),
              ),
            ],
          ),
        );
      },
    );
  }
}
