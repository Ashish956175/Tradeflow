import 'package:flutter/material.dart';

import '../../models/tradeflow_models.dart';
import '../../state/session_controller.dart';
import 'shared_widgets.dart';

class InventoryTab extends StatefulWidget {
  const InventoryTab({super.key, required this.sessionController});

  final SessionController sessionController;

  @override
  State<InventoryTab> createState() => _InventoryTabState();
}

class _InventoryTabState extends State<InventoryTab> {
  OrganizationInventorySummary? _summary;
  List<OrganizationInventoryItem> _items = const [];
  List<InventoryTransactionItem> _transactions = const [];
  bool _showTransactions = false;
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
        api.getInventoryTransactions(),
      ]);
      if (!mounted) return;
      setState(() {
        _summary = results[0] as OrganizationInventorySummary;
        _items = results[1] as List<OrganizationInventoryItem>;
        _transactions = results[2] as List<InventoryTransactionItem>;
      });
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  Future<void> _openStockInDialog({int? initialProductId}) async {
    final productCtrl =
        TextEditingController(text: initialProductId?.toString() ?? '');
    final qtyCtrl = TextEditingController();
    final costCtrl = TextEditingController();
    final reasonCtrl = TextEditingController();

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Stock In'),
        content: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextField(
                controller: productCtrl,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(labelText: 'Product ID'),
              ),
              TextField(
                controller: qtyCtrl,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(labelText: 'Quantity'),
              ),
              TextField(
                controller: costCtrl,
                keyboardType:
                    const TextInputType.numberWithOptions(decimal: true),
                decoration: const InputDecoration(labelText: 'Unit Cost'),
              ),
              TextField(
                controller: reasonCtrl,
                decoration: const InputDecoration(labelText: 'Reason'),
              ),
            ],
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.of(ctx).pop(true),
            child: const Text('Save'),
          ),
        ],
      ),
    );

    if (confirmed == true) {
      try {
        await widget.sessionController.apiService.stockIn(
          productId: int.parse(productCtrl.text.trim()),
          quantity: int.parse(qtyCtrl.text.trim()),
          unitCost: double.parse(costCtrl.text.trim()),
          reason: reasonCtrl.text.trim(),
        );
        if (!mounted) return;
        showFeedback(context, 'Stock-in recorded.');
        await _load();
      } catch (e) {
        if (!mounted) return;
        showFeedback(context, e.toString());
      }
    }
  }

  Future<void> _openStockOutDialog(int productId) async {
    final qtyCtrl = TextEditingController();
    final reasonCtrl = TextEditingController();
    String purpose = 'SALE';

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setDialogState) => AlertDialog(
          title: Text('Stock Out (Product #$productId)'),
          content: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextField(
                controller: qtyCtrl,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(labelText: 'Quantity'),
              ),
              const SizedBox(height: 8),
              DropdownButtonFormField<String>(
                initialValue: purpose,
                decoration: const InputDecoration(labelText: 'Purpose'),
                items: const [
                  DropdownMenuItem(value: 'SALE', child: Text('Sale')),
                  DropdownMenuItem(
                    value: 'INTERNAL_USE',
                    child: Text('Internal Use'),
                  ),
                  DropdownMenuItem(value: 'DAMAGE', child: Text('Damage')),
                  DropdownMenuItem(
                    value: 'RETURN_TO_SUPPLIER',
                    child: Text('Return to Supplier'),
                  ),
                  DropdownMenuItem(value: 'OTHER', child: Text('Other')),
                ],
                onChanged: (v) {
                  if (v != null) setDialogState(() => purpose = v);
                },
              ),
              TextField(
                controller: reasonCtrl,
                decoration: const InputDecoration(labelText: 'Reason'),
              ),
            ],
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(ctx).pop(false),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () => Navigator.of(ctx).pop(true),
              child: const Text('Submit'),
            ),
          ],
        ),
      ),
    );

    if (confirmed == true) {
      try {
        await widget.sessionController.apiService.stockOut(
          productId: productId,
          quantity: int.parse(qtyCtrl.text.trim()),
          purpose: purpose,
          reason: reasonCtrl.text.trim(),
        );
        if (!mounted) return;
        showFeedback(context, 'Stock-out recorded.');
        await _load();
      } catch (e) {
        if (!mounted) return;
        showFeedback(context, e.toString());
      }
    }
  }

  Future<void> _openAdjustDialog(int productId) async {
    final deltaCtrl = TextEditingController();
    final costCtrl = TextEditingController();
    final reasonCtrl = TextEditingController();

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: Text('Adjust Stock (Product #$productId)'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            TextField(
              controller: deltaCtrl,
              keyboardType: const TextInputType.numberWithOptions(signed: true),
              decoration: const InputDecoration(
                labelText: 'Adjustment (+/-)',
                hintText: 'e.g. 10 or -5',
              ),
            ),
            TextField(
              controller: costCtrl,
              keyboardType:
                  const TextInputType.numberWithOptions(decimal: true),
              decoration: const InputDecoration(
                labelText: 'Unit Cost (optional, positive adj.)',
              ),
            ),
            TextField(
              controller: reasonCtrl,
              decoration: const InputDecoration(labelText: 'Reason'),
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(ctx).pop(false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.of(ctx).pop(true),
            child: const Text('Adjust'),
          ),
        ],
      ),
    );

    if (confirmed == true) {
      try {
        final costText = costCtrl.text.trim();
        await widget.sessionController.apiService.adjustStock(
          productId: productId,
          adjustmentQuantity: int.parse(deltaCtrl.text.trim()),
          unitCost: costText.isEmpty ? null : double.parse(costText),
          reason: reasonCtrl.text.trim(),
        );
        if (!mounted) return;
        showFeedback(context, 'Inventory adjusted.');
        await _load();
      } catch (e) {
        if (!mounted) return;
        showFeedback(context, e.toString());
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    if (_loading) return const Center(child: CircularProgressIndicator());
    if (_error != null) return ErrorRetryView(message: _error!, onRetry: _load);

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
                KpiCard(
                  label: 'Products',
                  value: '${_summary!.totalProducts}',
                  icon: Icons.inventory_2_outlined,
                ),
                KpiCard(
                  label: 'Available Units',
                  value: '${_summary!.totalAvailableUnits}',
                  icon: Icons.check_circle_outline,
                ),
                KpiCard(
                  label: 'Reserved Units',
                  value: '${_summary!.totalReservedUnits}',
                  icon: Icons.lock_outline,
                ),
                KpiCard(
                  label: 'Low / Out of Stock',
                  value:
                      '${_summary!.lowStockProducts} / ${_summary!.outOfStockProducts}',
                  icon: Icons.warning_amber_outlined,
                ),
                KpiCard(
                  label: 'Inventory Value',
                  value: _summary!.totalInventoryValue.toStringAsFixed(2),
                  icon: Icons.payments_outlined,
                ),
              ],
            ),
          const SizedBox(height: 16),
          Wrap(
            spacing: 12,
            runSpacing: 8,
            alignment: WrapAlignment.spaceBetween,
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              SegmentedButton<bool>(
                segments: const [
                  ButtonSegment(value: false, label: Text('Stock Levels')),
                  ButtonSegment(value: true, label: Text('Transactions')),
                ],
                selected: {_showTransactions},
                onSelectionChanged: (sel) =>
                    setState(() => _showTransactions = sel.first),
              ),
              Row(
                mainAxisSize: MainAxisSize.min,
                children: [
                  FilledButton.icon(
                    onPressed: () => _openStockInDialog(),
                    icon: const Icon(Icons.add),
                    label: const Text('Stock In'),
                  ),
                  const SizedBox(width: 8),
                  IconButton(onPressed: _load, icon: const Icon(Icons.refresh)),
                ],
              ),
            ],
          ),
          const SizedBox(height: 12),
          if (!_showTransactions) ...[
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
                      'Product #${item.productId} | '
                      'On hand: ${item.onHandQuantity} ${item.unit} | '
                      'Reserved: ${item.reservedQuantity} | '
                      'Avg cost: ${item.averageUnitCost.toStringAsFixed(2)}',
                    ),
                    trailing: Wrap(
                      spacing: 6,
                      crossAxisAlignment: WrapCrossAlignment.center,
                      children: [
                        Chip(label: Text('Avail: ${item.availableQuantity}')),
                        PopupMenuButton<String>(
                          onSelected: (action) {
                            if (action == 'in') {
                              _openStockInDialog(
                                initialProductId: item.productId,
                              );
                            } else if (action == 'out') {
                              _openStockOutDialog(item.productId);
                            } else if (action == 'adjust') {
                              _openAdjustDialog(item.productId);
                            }
                          },
                          itemBuilder: (_) => const [
                            PopupMenuItem(value: 'in', child: Text('Stock In')),
                            PopupMenuItem(
                              value: 'out',
                              child: Text('Stock Out'),
                            ),
                            PopupMenuItem(
                              value: 'adjust',
                              child: Text('Adjust'),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ),
              ),
          ] else ...[
            if (_transactions.isEmpty)
              const Card(
                child: Padding(
                  padding: EdgeInsets.all(24),
                  child: Text('No inventory transactions recorded yet.'),
                ),
              )
            else
              ..._transactions.map(
                (tx) => Card(
                  child: ListTile(
                    title: Text(
                      '${tx.transactionType} - ${tx.productName} (${tx.quantity})',
                    ),
                    subtitle: Text(
                      'On-hand: ${tx.previousOnHandQuantity} -> ${tx.newOnHandQuantity} | '
                      '${tx.reason}',
                    ),
                    trailing: Text(tx.totalCost.toStringAsFixed(2)),
                  ),
                ),
              ),
          ],
        ],
      ),
    );
  }
}
