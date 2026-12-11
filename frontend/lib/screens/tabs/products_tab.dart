import 'package:flutter/material.dart';

import '../../models/tradeflow_models.dart';
import '../../state/session_controller.dart';
import 'shared_widgets.dart';

class ProductsTab extends StatefulWidget {
  const ProductsTab({super.key, required this.sessionController});

  final SessionController sessionController;

  @override
  State<ProductsTab> createState() => _ProductsTabState();
}

class _ProductsTabState extends State<ProductsTab> {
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

  Future<void> _openCreateProductDialog() async {
    final nameCtrl = TextEditingController();
    final descCtrl = TextEditingController();
    final skuCtrl = TextEditingController();
    final priceCtrl = TextEditingController();
    final qtyCtrl = TextEditingController(text: '0');
    final unitCtrl = TextEditingController(text: 'UNIT');

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Create Product'),
        content: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextField(
                controller: nameCtrl,
                decoration: const InputDecoration(labelText: 'Name'),
              ),
              TextField(
                controller: descCtrl,
                decoration:
                    const InputDecoration(labelText: 'Description (optional)'),
              ),
              TextField(
                controller: skuCtrl,
                decoration: const InputDecoration(labelText: 'SKU'),
              ),
              TextField(
                controller: priceCtrl,
                keyboardType:
                    const TextInputType.numberWithOptions(decimal: true),
                decoration: const InputDecoration(labelText: 'Unit Price'),
              ),
              TextField(
                controller: qtyCtrl,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(labelText: 'Initial Quantity'),
              ),
              TextField(
                controller: unitCtrl,
                decoration: const InputDecoration(labelText: 'Unit (e.g. BOX)'),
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
            child: const Text('Create'),
          ),
        ],
      ),
    );

    if (confirmed == true) {
      try {
        await widget.sessionController.apiService.createProduct(
          name: nameCtrl.text.trim(),
          description: descCtrl.text.trim(),
          sku: skuCtrl.text.trim(),
          unitPrice: double.parse(priceCtrl.text.trim()),
          availableQuantity: int.parse(qtyCtrl.text.trim()),
          unit: unitCtrl.text.trim(),
        );
        if (!mounted) return;
        showFeedback(context, 'Product created.');
        await _load();
      } catch (e) {
        if (!mounted) return;
        showFeedback(context, e.toString());
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final role = widget.sessionController.session?.role;
    final canCreateProduct = role == 'SUPPLIER' || role == 'ADMIN';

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
              if (canCreateProduct) ...[
                const SizedBox(width: 8),
                FilledButton.icon(
                  onPressed: _openCreateProductDialog,
                  icon: const Icon(Icons.add),
                  label: const Text('New Product'),
                ),
              ],
            ],
          ),
        ),
        Expanded(
          child: _loading
              ? const Center(child: CircularProgressIndicator())
              : _error != null
                  ? ErrorRetryView(message: _error!, onRetry: _load)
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
                                subtitle: Text(
                                  'Product #${p.id} | ${p.description ?? p.unit}',
                                ),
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
