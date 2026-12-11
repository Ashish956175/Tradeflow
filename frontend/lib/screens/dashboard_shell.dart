import 'package:flutter/material.dart';

import '../models/tradeflow_models.dart';
import '../state/session_controller.dart';

class DashboardShell extends StatefulWidget {
  const DashboardShell({
    super.key,
    required this.sessionController,
  });

  final SessionController sessionController;

  @override
  State<DashboardShell> createState() => _DashboardShellState();
}

class _DashboardShellState extends State<DashboardShell> {
  int _selectedIndex = 0;

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: widget.sessionController,
      builder: (context, _) {
        final controller = widget.sessionController;
        final activeOrg = controller.activeOrganization;
        final isWide = MediaQuery.of(context).size.width >= 820;

        final pages = [
          _InventoryTab(sessionController: controller),
          _ProductsTab(sessionController: controller),
          _ProcurementTab(sessionController: controller),
          _OrdersTab(sessionController: controller),
          _CopilotTab(sessionController: controller),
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
                tooltip: 'Sign Out',
                onPressed: controller.logout,
                icon: const Icon(Icons.logout),
              ),
            ],
          ),
          body: Row(
            children: [
              if (isWide)
                NavigationRail(
                  selectedIndex: _selectedIndex,
                  onDestinationSelected: (i) =>
                      setState(() => _selectedIndex = i),
                  labelType: NavigationRailLabelType.all,
                  destinations: const [
                    NavigationRailDestination(
                      icon: Icon(Icons.inventory_2_outlined),
                      selectedIcon: Icon(Icons.inventory_2),
                      label: Text('Inventory'),
                    ),
                    NavigationRailDestination(
                      icon: Icon(Icons.category_outlined),
                      selectedIcon: Icon(Icons.category),
                      label: Text('Products'),
                    ),
                    NavigationRailDestination(
                      icon: Icon(Icons.request_quote_outlined),
                      selectedIcon: Icon(Icons.request_quote),
                      label: Text('RFQs'),
                    ),
                    NavigationRailDestination(
                      icon: Icon(Icons.local_shipping_outlined),
                      selectedIcon: Icon(Icons.local_shipping),
                      label: Text('Orders'),
                    ),
                    NavigationRailDestination(
                      icon: Icon(Icons.auto_awesome_outlined),
                      selectedIcon: Icon(Icons.auto_awesome),
                      label: Text('AI Copilot'),
                    ),
                  ],
                ),
              Expanded(
                child: KeyedSubtree(
                  key: ValueKey('${activeOrg?.organizationId}-$_selectedIndex'),
                  child: pages[_selectedIndex],
                ),
              ),
            ],
          ),
          bottomNavigationBar: isWide
              ? null
              : NavigationBar(
                  selectedIndex: _selectedIndex,
                  onDestinationSelected: (i) =>
                      setState(() => _selectedIndex = i),
                  destinations: const [
                    NavigationDestination(
                      icon: Icon(Icons.inventory_2_outlined),
                      label: 'Inventory',
                    ),
                    NavigationDestination(
                      icon: Icon(Icons.category_outlined),
                      label: 'Products',
                    ),
                    NavigationDestination(
                      icon: Icon(Icons.request_quote_outlined),
                      label: 'RFQs',
                    ),
                    NavigationDestination(
                      icon: Icon(Icons.local_shipping_outlined),
                      label: 'Orders',
                    ),
                    NavigationDestination(
                      icon: Icon(Icons.auto_awesome_outlined),
                      label: 'Copilot',
                    ),
                  ],
                ),
        );
      },
    );
  }
}

class _InventoryTab extends StatefulWidget {
  const _InventoryTab({required this.sessionController});
  final SessionController sessionController;

  @override
  State<_InventoryTab> createState() => _InventoryTabState();
}

class _InventoryTabState extends State<_InventoryTab> {
  OrganizationInventorySummary? _summary;
  List<OrganizationInventoryItem> _items = const [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final api = widget.sessionController.apiService;
      final results = await Future.wait([
        api.getInventorySummary(),
        api.getInventoryItems(),
      ]);
      if (!mounted) return;
      setState(() {
        _summary = results[0] as OrganizationInventorySummary;
        _items = results[1] as List<OrganizationInventoryItem>;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = e.toString());
    } finally {
      if (mounted) {
        setState(() => _loading = false);
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    if (_loading) {
      return const Center(child: CircularProgressIndicator());
    }
    if (_error != null) {
      return _ErrorRetry(message: _error!, onRetry: _load);
    }

    return RefreshIndicator(
      onRefresh: _load,
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          if (_summary != null)
            Wrap(
              spacing: 12,
              runSpacing: 12,
              children: [
                _KpiCard(
                  label: 'Products',
                  value: '${_summary!.totalProducts}',
                  icon: Icons.inventory_2_outlined,
                ),
                _KpiCard(
                  label: 'Available Units',
                  value: '${_summary!.totalAvailableUnits}',
                  icon: Icons.check_circle_outline,
                ),
                _KpiCard(
                  label: 'Reserved Units',
                  value: '${_summary!.totalReservedUnits}',
                  icon: Icons.lock_outline,
                ),
                _KpiCard(
                  label: 'Low / Out of Stock',
                  value:
                      '${_summary!.lowStockProducts} / ${_summary!.outOfStockProducts}',
                  icon: Icons.warning_amber_outlined,
                ),
                _KpiCard(
                  label: 'Inventory Value',
                  value: _summary!.totalInventoryValue.toStringAsFixed(2),
                  icon: Icons.payments_outlined,
                ),
              ],
            ),
          const SizedBox(height: 20),
          Row(
            mainAxisAlignment: MainAxisAlignment.spaceBetween,
            children: [
              Text(
                'Organization Stock',
                style: Theme.of(context).textTheme.titleMedium,
              ),
              IconButton(onPressed: _load, icon: const Icon(Icons.refresh)),
            ],
          ),
          if (_items.isEmpty)
            const Card(
              child: Padding(
                padding: EdgeInsets.all(24),
                child: Text('No organization inventory records yet.'),
              ),
            )
          else
            ..._items.map(
              (item) => Card(
                child: ListTile(
                  title: Text('${item.productName} (${item.productSku})'),
                  subtitle: Text(
                    'On hand: ${item.onHandQuantity} ${item.unit} | '
                    'Reserved: ${item.reservedQuantity} | '
                    'Avg cost: ${item.averageUnitCost.toStringAsFixed(2)}',
                  ),
                  trailing: Chip(
                    label: Text('Avail: ${item.availableQuantity}'),
                  ),
                ),
              ),
            ),
        ],
      ),
    );
  }
}

class _ProductsTab extends StatefulWidget {
  const _ProductsTab({required this.sessionController});
  final SessionController sessionController;

  @override
  State<_ProductsTab> createState() => _ProductsTabState();
}

class _ProductsTabState extends State<_ProductsTab> {
  final _searchController = TextEditingController();
  List<ProductItem> _products = const [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  @override
  void dispose() {
    _searchController.dispose();
    super.dispose();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final list = await widget.sessionController.apiService.getProducts(
        keyword: _searchController.text,
      );
      if (!mounted) return;
      setState(() => _products = list);
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.all(16),
          child: Row(
            children: [
              Expanded(
                child: TextField(
                  controller: _searchController,
                  decoration: const InputDecoration(
                    labelText: 'Search products',
                    prefixIcon: Icon(Icons.search),
                    border: OutlineInputBorder(),
                  ),
                  onSubmitted: (_) => _load(),
                ),
              ),
              const SizedBox(width: 8),
              FilledButton(onPressed: _load, child: const Text('Search')),
            ],
          ),
        ),
        Expanded(
          child: _loading
              ? const Center(child: CircularProgressIndicator())
              : _error != null
                  ? _ErrorRetry(message: _error!, onRetry: _load)
                  : _products.isEmpty
                      ? const Center(child: Text('No products found.'))
                      : ListView.builder(
                          padding: const EdgeInsets.symmetric(horizontal: 16),
                          itemCount: _products.length,
                          itemBuilder: (context, index) {
                            final p = _products[index];
                            return Card(
                              child: ListTile(
                                title: Text('${p.name} (${p.sku})'),
                                subtitle: Text(p.description ?? p.unit),
                                trailing: Text(
                                  '${p.unitPrice.toStringAsFixed(2)} / ${p.unit}',
                                ),
                              ),
                            );
                          },
                        ),
        ),
      ],
    );
  }
}

class _ProcurementTab extends StatefulWidget {
  const _ProcurementTab({required this.sessionController});
  final SessionController sessionController;

  @override
  State<_ProcurementTab> createState() => _ProcurementTabState();
}

class _ProcurementTabState extends State<_ProcurementTab> {
  List<ProcurementRequestItem> _requests = const [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final list =
          await widget.sessionController.apiService.getProcurementRequests();
      if (!mounted) return;
      setState(() => _requests = list);
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _showAnalysis(int requestId) async {
    try {
      final analysis =
          await widget.sessionController.apiService.analyzeQuotations(requestId);
      if (!mounted) return;
      await showDialog<void>(
        context: context,
        builder: (context) => AlertDialog(
          title: Text('AI Quotation Analysis (RFQ #$requestId)'),
          content: SingleChildScrollView(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(analysis.executiveSummary),
                if (analysis.recommendedQuotationId != null) ...[
                  const SizedBox(height: 12),
                  Text(
                    'Recommended Quotation ID: #${analysis.recommendedQuotationId}',
                    style: const TextStyle(fontWeight: FontWeight.bold),
                  ),
                ],
                if (analysis.recommendationRationale != null) ...[
                  const SizedBox(height: 4),
                  Text(analysis.recommendationRationale!),
                ],
                const SizedBox(height: 12),
                Text(
                  analysis.disclaimer,
                  style: Theme.of(context).textTheme.bodySmall,
                ),
              ],
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(context).pop(),
              child: const Text('Close'),
            ),
          ],
        ),
      );
    } catch (e) {
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(e.toString())),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    final org = widget.sessionController.activeOrganization;
    if (org != null && !org.hasBuyerCapability) {
      return const Center(
        child: Text('Switch to a Buyer-capable organization to view RFQs.'),
      );
    }
    if (_loading) return const Center(child: CircularProgressIndicator());
    if (_error != null) return _ErrorRetry(message: _error!, onRetry: _load);
    if (_requests.isEmpty) {
      return const Center(child: Text('No procurement requests yet.'));
    }

    return ListView.builder(
      padding: const EdgeInsets.all(16),
      itemCount: _requests.length,
      itemBuilder: (context, index) {
        final req = _requests[index];
        return Card(
          child: ListTile(
            title: Text('RFQ #${req.id} - ${req.productName}'),
            subtitle: Text(
              'Qty: ${req.requestedQuantity} | Status: ${req.status}',
            ),
            trailing: OutlinedButton.icon(
              onPressed: () => _showAnalysis(req.id),
              icon: const Icon(Icons.auto_awesome, size: 18),
              label: const Text('AI Analyze'),
            ),
          ),
        );
      },
    );
  }
}

class _OrdersTab extends StatefulWidget {
  const _OrdersTab({required this.sessionController});
  final SessionController sessionController;

  @override
  State<_OrdersTab> createState() => _OrdersTabState();
}

class _OrdersTabState extends State<_OrdersTab> {
  List<PurchaseOrderItem> _orders = const [];
  String? _statusFilter;
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final list = await widget.sessionController.apiService
          .getOrganizationOrders(status: _statusFilter);
      if (!mounted) return;
      setState(() => _orders = list);
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    const statuses = <String?>[
      null,
      'CREATED',
      'CONFIRMED',
      'SHIPPED',
      'DELIVERED',
      'CANCELLED',
    ];

    return Column(
      children: [
        SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          padding: const EdgeInsets.all(12),
          child: Row(
            children: statuses
                .map(
                  (status) => Padding(
                    padding: const EdgeInsets.only(right: 8),
                    child: ChoiceChip(
                      label: Text(status ?? 'ALL'),
                      selected: _statusFilter == status,
                      onSelected: (_) {
                        setState(() => _statusFilter = status);
                        _load();
                      },
                    ),
                  ),
                )
                .toList(),
          ),
        ),
        Expanded(
          child: _loading
              ? const Center(child: CircularProgressIndicator())
              : _error != null
                  ? _ErrorRetry(message: _error!, onRetry: _load)
                  : _orders.isEmpty
                      ? const Center(child: Text('No purchase orders found.'))
                      : ListView.builder(
                          padding: const EdgeInsets.symmetric(horizontal: 16),
                          itemCount: _orders.length,
                          itemBuilder: (context, index) {
                            final order = _orders[index];
                            return Card(
                              child: ListTile(
                                title: Text(order.orderNumber),
                                subtitle: Text(
                                  'Qty: ${order.orderedQuantity} | '
                                  'Total: ${order.totalAmount.toStringAsFixed(2)} | '
                                  'ETA: ${order.expectedDeliveryDate}',
                                ),
                                trailing: Chip(label: Text(order.status)),
                              ),
                            );
                          },
                        ),
        ),
      ],
    );
  }
}

class _CopilotTab extends StatefulWidget {
  const _CopilotTab({required this.sessionController});
  final SessionController sessionController;

  @override
  State<_CopilotTab> createState() => _CopilotTabState();
}

class _CopilotTabState extends State<_CopilotTab> {
  final _questionController = TextEditingController();
  final List<CopilotAnswer> _history = [];
  bool _sending = false;
  String? _error;

  @override
  void dispose() {
    _questionController.dispose();
    super.dispose();
  }

  Future<void> _send() async {
    final question = _questionController.text.trim();
    if (question.isEmpty || _sending) return;
    setState(() {
      _sending = true;
      _error = null;
    });
    try {
      final answer =
          await widget.sessionController.apiService.askCopilot(question);
      if (!mounted) return;
      _questionController.clear();
      setState(() => _history.add(answer));
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        Expanded(
          child: _history.isEmpty
              ? const Center(
                  child: Padding(
                    padding: EdgeInsets.all(24),
                    child: Text(
                      'Ask TradeFlow Copilot about your inventory summary, low-stock items, RFQs, or orders.',
                      textAlign: TextAlign.center,
                    ),
                  ),
                )
              : ListView.builder(
                  padding: const EdgeInsets.all(16),
                  itemCount: _history.length,
                  itemBuilder: (context, index) {
                    final item = _history[index];
                    return Card(
                      child: Padding(
                        padding: const EdgeInsets.all(16),
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Text(
                              'You: ${item.question}',
                              style: const TextStyle(
                                fontWeight: FontWeight.bold,
                              ),
                            ),
                            const SizedBox(height: 8),
                            Text(item.answer),
                            const SizedBox(height: 8),
                            Text(
                              item.disclaimer,
                              style: Theme.of(context).textTheme.bodySmall,
                            ),
                          ],
                        ),
                      ),
                    );
                  },
                ),
        ),
        if (_error != null)
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: Text(
              _error!,
              style: TextStyle(color: Theme.of(context).colorScheme.error),
            ),
          ),
        Padding(
          padding: const EdgeInsets.all(16),
          child: Row(
            children: [
              Expanded(
                child: TextField(
                  controller: _questionController,
                  decoration: const InputDecoration(
                    labelText: 'Ask TradeFlow Copilot',
                    border: OutlineInputBorder(),
                  ),
                  onSubmitted: (_) => _send(),
                ),
              ),
              const SizedBox(width: 8),
              FilledButton.icon(
                onPressed: _sending ? null : _send,
                icon: _sending
                    ? const SizedBox(
                        width: 16,
                        height: 16,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : const Icon(Icons.send),
                label: const Text('Ask'),
              ),
            ],
          ),
        ),
      ],
    );
  }
}

class _KpiCard extends StatelessWidget {
  const _KpiCard({
    required this.label,
    required this.value,
    required this.icon,
  });

  final String label;
  final String value;
  final IconData icon;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      width: 190,
      child: Card(
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Icon(icon, color: Theme.of(context).colorScheme.primary),
              const SizedBox(height: 8),
              Text(
                value,
                style: Theme.of(context).textTheme.titleLarge?.copyWith(
                      fontWeight: FontWeight.bold,
                    ),
              ),
              Text(label, style: Theme.of(context).textTheme.bodySmall),
            ],
          ),
        ),
      ),
    );
  }
}

class _ErrorRetry extends StatelessWidget {
  const _ErrorRetry({required this.message, required this.onRetry});
  final String message;
  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Padding(
        padding: const EdgeInsets.all(24),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Text(message, textAlign: TextAlign.center),
            const SizedBox(height: 12),
            FilledButton.icon(
              onPressed: onRetry,
              icon: const Icon(Icons.refresh),
              label: const Text('Retry'),
            ),
          ],
        ),
      ),
    );
  }
}
