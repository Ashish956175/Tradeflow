import 'package:flutter/material.dart';

import '../../models/tradeflow_models.dart';
import '../../state/session_controller.dart';
import 'shared_widgets.dart';

class ProcurementTab extends StatefulWidget {
  const ProcurementTab({super.key, required this.sessionController});

  final SessionController sessionController;

  @override
  State<ProcurementTab> createState() => _ProcurementTabState();
}

class _ProcurementTabState extends State<ProcurementTab> {
  List<ProcurementRequestItem> _requests = const [];
  bool _loading = true;
  String? _error;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final org = widget.sessionController.activeOrganization;
    if (org != null && !org.hasBuyerCapability) {
      setState(() {
        _loading = false;
        _requests = const [];
      });
      return;
    }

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

  Future<void> _openCreateRfqDialog() async {
    final productCtrl = TextEditingController();
    final qtyCtrl = TextEditingController();
    final priceCtrl = TextEditingController();
    final addrCtrl = TextEditingController();
    final dateCtrl = TextEditingController(
      text: DateTime.now()
          .add(const Duration(days: 14))
          .toIso8601String()
          .split('T')
          .first,
    );

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('Create Procurement Request (RFQ)'),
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
                controller: priceCtrl,
                keyboardType:
                    const TextInputType.numberWithOptions(decimal: true),
                decoration: const InputDecoration(
                  labelText: 'Target Unit Price (optional)',
                ),
              ),
              TextField(
                controller: addrCtrl,
                decoration: const InputDecoration(labelText: 'Delivery Address'),
              ),
              TextField(
                controller: dateCtrl,
                decoration: const InputDecoration(
                  labelText: 'Required Date (YYYY-MM-DD)',
                ),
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
            child: const Text('Create RFQ'),
          ),
        ],
      ),
    );

    if (confirmed == true) {
      try {
        final priceText = priceCtrl.text.trim();
        await widget.sessionController.apiService.createProcurementRequest(
          productId: int.parse(productCtrl.text.trim()),
          requestedQuantity: int.parse(qtyCtrl.text.trim()),
          targetUnitPrice: priceText.isEmpty ? null : double.parse(priceText),
          deliveryAddress: addrCtrl.text.trim(),
          requiredDeliveryDate: dateCtrl.text.trim(),
        );
        if (!mounted) return;
        showFeedback(context, 'Procurement request created.');
        await _load();
      } catch (e) {
        if (!mounted) return;
        showFeedback(context, e.toString());
      }
    }
  }

  Future<void> _openSubmitQuotationDialog() async {
    final org = widget.sessionController.activeOrganization;
    if (org == null) return;

    List<SupplierItem> suppliers = const [];
    try {
      suppliers = await widget.sessionController.apiService
          .getOrganizationSuppliers(org.organizationId);
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
      return;
    }

    if (!mounted) return;
    if (suppliers.isEmpty) {
      showFeedback(
        context,
        'Create a supplier profile under Organization tab before quoting.',
      );
      return;
    }

    int selectedSupplierId = suppliers.first.id;
    final rfqCtrl = TextEditingController();
    final priceCtrl = TextEditingController();
    final qtyCtrl = TextEditingController();
    final dateCtrl = TextEditingController(
      text: DateTime.now()
          .add(const Duration(days: 10))
          .toIso8601String()
          .split('T')
          .first,
    );

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (ctx) => StatefulBuilder(
        builder: (ctx, setDialogState) => AlertDialog(
          title: const Text('Submit Supplier Quotation'),
          content: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                DropdownButtonFormField<int>(
                  initialValue: selectedSupplierId,
                  decoration: const InputDecoration(labelText: 'Supplier Profile'),
                  items: suppliers
                      .map(
                        (s) => DropdownMenuItem<int>(
                          value: s.id,
                          child: Text('${s.name} (#${s.id})'),
                        ),
                      )
                      .toList(),
                  onChanged: (v) {
                    if (v != null) setDialogState(() => selectedSupplierId = v);
                  },
                ),
                TextField(
                  controller: rfqCtrl,
                  keyboardType: TextInputType.number,
                  decoration:
                      const InputDecoration(labelText: 'Procurement Request ID'),
                ),
                TextField(
                  controller: priceCtrl,
                  keyboardType:
                      const TextInputType.numberWithOptions(decimal: true),
                  decoration:
                      const InputDecoration(labelText: 'Offered Unit Price'),
                ),
                TextField(
                  controller: qtyCtrl,
                  keyboardType: TextInputType.number,
                  decoration:
                      const InputDecoration(labelText: 'Offered Quantity'),
                ),
                TextField(
                  controller: dateCtrl,
                  decoration: const InputDecoration(
                    labelText: 'Est. Delivery Date (YYYY-MM-DD)',
                  ),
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
              child: const Text('Submit'),
            ),
          ],
        ),
      ),
    );

    if (confirmed == true) {
      try {
        await widget.sessionController.apiService.submitQuotation(
          procurementRequestId: int.parse(rfqCtrl.text.trim()),
          supplierId: selectedSupplierId,
          offeredUnitPrice: double.parse(priceCtrl.text.trim()),
          offeredQuantity: int.parse(qtyCtrl.text.trim()),
          estimatedDeliveryDate: dateCtrl.text.trim(),
        );
        if (!mounted) return;
        showFeedback(context, 'Quotation submitted.');
      } catch (e) {
        if (!mounted) return;
        showFeedback(context, e.toString());
      }
    }
  }

  Future<void> _openComparisonDialog(int requestId) async {
    try {
      final comparison =
          await widget.sessionController.apiService.compareQuotations(requestId);
      if (!mounted) return;

      await showDialog<void>(
        context: context,
        builder: (ctx) => AlertDialog(
          title: Text('Quotations for RFQ #$requestId'),
          content: SizedBox(
            width: 520,
            child: comparison.quotations.isEmpty
                ? const Text('No quotations submitted yet.')
                : ListView.builder(
                    shrinkWrap: true,
                    itemCount: comparison.quotations.length,
                    itemBuilder: (_, index) {
                      final q = comparison.quotations[index];
                      return Card(
                        child: Padding(
                          padding: const EdgeInsets.all(12),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Row(
                                mainAxisAlignment:
                                    MainAxisAlignment.spaceBetween,
                                children: [
                                  Text(
                                    '${q.supplierName} (#${q.quotationId})',
                                    style: const TextStyle(
                                      fontWeight: FontWeight.bold,
                                    ),
                                  ),
                                  Chip(label: Text(q.status)),
                                ],
                              ),
                              Text(
                                'Unit: ${q.offeredUnitPrice.toStringAsFixed(2)} | '
                                'Qty: ${q.offeredQuantity} | '
                                'Total: ${q.estimatedTotalAmount.toStringAsFixed(2)} | '
                                'ETA: ${q.estimatedDeliveryDate}',
                              ),
                              const SizedBox(height: 6),
                              Wrap(
                                spacing: 6,
                                children: [
                                  if (q.lowestPrice)
                                    const Chip(label: Text('Lowest Price')),
                                  if (q.fastestDelivery)
                                    const Chip(label: Text('Fastest Delivery')),
                                  if (q.status == 'SUBMITTED') ...[
                                    FilledButton.tonal(
                                      onPressed: () async {
                                        Navigator.of(ctx).pop();
                                        await _acceptQuotation(q.quotationId);
                                      },
                                      child: const Text('Accept'),
                                    ),
                                    OutlinedButton(
                                      onPressed: () async {
                                        Navigator.of(ctx).pop();
                                        await _rejectQuotation(q.quotationId);
                                      },
                                      child: const Text('Reject'),
                                    ),
                                  ],
                                  if (q.status == 'ACCEPTED')
                                    FilledButton(
                                      onPressed: () async {
                                        Navigator.of(ctx).pop();
                                        await _createOrder(q.quotationId);
                                      },
                                      child: const Text('Create Purchase Order'),
                                    ),
                                ],
                              ),
                            ],
                          ),
                        ),
                      );
                    },
                  ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(ctx).pop(),
              child: const Text('Close'),
            ),
          ],
        ),
      );
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
    }
  }

  Future<void> _acceptQuotation(int quotationId) async {
    try {
      await widget.sessionController.apiService.acceptQuotation(quotationId);
      if (!mounted) return;
      showFeedback(context, 'Quotation #$quotationId accepted.');
      await _load();
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
    }
  }

  Future<void> _rejectQuotation(int quotationId) async {
    try {
      await widget.sessionController.apiService.rejectQuotation(quotationId);
      if (!mounted) return;
      showFeedback(context, 'Quotation #$quotationId rejected.');
      await _load();
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
    }
  }

  Future<void> _createOrder(int quotationId) async {
    try {
      final po = await widget.sessionController.apiService
          .createOrderFromQuotation(quotationId);
      if (!mounted) return;
      showFeedback(context, 'Created Purchase Order ${po.orderNumber}.');
      await _load();
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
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
      showFeedback(context, e.toString());
    }
  }

  @override
  Widget build(BuildContext context) {
    final org = widget.sessionController.activeOrganization;
    final canBuy = org?.hasBuyerCapability ?? false;
    final canSupply = org?.hasSupplierCapability ?? false;

    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.all(16),
          child: Row(
            children: [
              Text(
                'RFQs & Quotations',
                style: Theme.of(context).textTheme.titleMedium,
              ),
              const Spacer(),
              if (canSupply)
                OutlinedButton.icon(
                  onPressed: _openSubmitQuotationDialog,
                  icon: const Icon(Icons.request_quote_outlined),
                  label: const Text('Submit Quotation'),
                ),
              if (canBuy) ...[
                const SizedBox(width: 8),
                FilledButton.icon(
                  onPressed: _openCreateRfqDialog,
                  icon: const Icon(Icons.add),
                  label: const Text('New RFQ'),
                ),
              ],
            ],
          ),
        ),
        Expanded(
          child: !canBuy
              ? const Center(
                  child: Text(
                    'Supplier-capable members can submit quotations using the button above.',
                  ),
                )
              : _loading
                  ? const Center(child: CircularProgressIndicator())
                  : _error != null
                      ? ErrorRetryView(message: _error!, onRetry: _load)
                      : _requests.isEmpty
                          ? const Center(
                              child: Text('No procurement requests yet.'),
                            )
                          : ListView.builder(
                              padding:
                                  const EdgeInsets.symmetric(horizontal: 16),
                              itemCount: _requests.length,
                              itemBuilder: (context, index) {
                                final req = _requests[index];
                                return Card(
                                  child: ListTile(
                                    title: Text(
                                      'RFQ #${req.id} - ${req.productName}',
                                    ),
                                    subtitle: Text(
                                      'Qty: ${req.requestedQuantity} | Status: ${req.status}',
                                    ),
                                    trailing: Wrap(
                                      spacing: 8,
                                      children: [
                                        OutlinedButton(
                                          onPressed: () =>
                                              _openComparisonDialog(req.id),
                                          child: const Text('Compare'),
                                        ),
                                        OutlinedButton.icon(
                                          onPressed: () =>
                                              _showAnalysis(req.id),
                                          icon: const Icon(
                                            Icons.auto_awesome,
                                            size: 16,
                                          ),
                                          label: const Text('AI Analyze'),
                                        ),
                                      ],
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
