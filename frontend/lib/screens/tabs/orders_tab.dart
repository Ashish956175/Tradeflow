import 'package:flutter/material.dart';

import '../../models/tradeflow_models.dart';
import '../../state/session_controller.dart';
import 'shared_widgets.dart';

class OrdersTab extends StatefulWidget {
  const OrdersTab({super.key, required this.sessionController});

  final SessionController sessionController;

  @override
  State<OrdersTab> createState() => _OrdersTabState();
}

class _OrdersTabState extends State<OrdersTab> {
  static const List<String> _statuses = [
    'ALL',
    'CREATED',
    'CONFIRMED',
    'SHIPPED',
    'DELIVERED',
    'CANCELLED',
  ];

  String _statusFilter = 'ALL';
  Future<List<PurchaseOrderItem>>? _future;
  int? _loadedOrgId;

  @override
  void initState() {
    super.initState();
    _reload();
  }

  @override
  void didUpdateWidget(covariant OrdersTab oldWidget) {
    super.didUpdateWidget(oldWidget);
    final orgId = widget.sessionController.activeOrganization?.organizationId;
    if (orgId != _loadedOrgId) {
      _reload();
    }
  }

  void _reload() {
    _loadedOrgId = widget.sessionController.activeOrganization?.organizationId;
    _future = widget.sessionController.apiService.getOrganizationOrders(
      status: _statusFilter == 'ALL' ? null : _statusFilter,
    );
  }

  Future<void> _runOrderAction(
    Future<PurchaseOrderItem> Function() action,
    String successPrefix,
  ) async {
    try {
      final updated = await action();
      if (!mounted) return;
      showFeedback(
        context,
        '$successPrefix: ${updated.orderNumber} (${updated.status})',
      );
      setState(_reload);
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
    }
  }

  Future<void> _showPayDialog(PurchaseOrderItem order) async {
    var paymentMethod = 'BANK_TRANSFER';
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: Text('Pay ${order.orderNumber}'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Text('Amount: \$${order.totalAmount.toStringAsFixed(2)}'),
            const SizedBox(height: 12),
            DropdownButtonFormField<String>(
              initialValue: paymentMethod,
              decoration: const InputDecoration(
                labelText: 'Payment Method',
                border: OutlineInputBorder(),
              ),
              items: const [
                DropdownMenuItem(
                  value: 'BANK_TRANSFER',
                  child: Text('BANK_TRANSFER'),
                ),
                DropdownMenuItem(value: 'CARD', child: Text('CARD')),
                DropdownMenuItem(value: 'UPI', child: Text('UPI')),
                DropdownMenuItem(value: 'CASH', child: Text('CASH')),
              ],
              onChanged: (value) {
                if (value != null) {
                  paymentMethod = value;
                }
              },
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.of(dialogContext).pop(true),
            child: const Text('Submit Payment'),
          ),
        ],
      ),
    );

    if (confirmed != true) return;
    try {
      final payment = await widget.sessionController.apiService.createPayment(
        purchaseOrderId: order.id,
        paymentMethod: paymentMethod,
      );
      if (!mounted) return;
      showFeedback(
        context,
        'Payment #${payment.id} recorded (${payment.status})',
      );
      setState(_reload);
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
    }
  }

  Future<void> _showCreateShipmentDialog(PurchaseOrderItem order) async {
    final formKey = GlobalKey<FormState>();
    final carrierCtrl = TextEditingController(text: 'BlueDart Logistics');
    final trackingCtrl = TextEditingController(
      text: 'TRK-${order.id}-${DateTime.now().millisecondsSinceEpoch % 10000}',
    );
    final addressCtrl = TextEditingController();
    final defaultDate = DateTime.now()
        .add(const Duration(days: 3))
        .toIso8601String()
        .split('T')
        .first;
    final dateCtrl = TextEditingController(text: defaultDate);

    final created = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: Text('Create Shipment for ${order.orderNumber}'),
        content: Form(
          key: formKey,
          child: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                TextFormField(
                  controller: carrierCtrl,
                  decoration: const InputDecoration(labelText: 'Carrier Name'),
                  validator: (v) =>
                      v == null || v.trim().isEmpty ? 'Required' : null,
                ),
                const SizedBox(height: 8),
                TextFormField(
                  controller: trackingCtrl,
                  decoration:
                      const InputDecoration(labelText: 'Tracking Number'),
                  validator: (v) =>
                      v == null || v.trim().isEmpty ? 'Required' : null,
                ),
                const SizedBox(height: 8),
                TextFormField(
                  controller: addressCtrl,
                  decoration:
                      const InputDecoration(labelText: 'Delivery Address'),
                  validator: (v) =>
                      v == null || v.trim().isEmpty ? 'Required' : null,
                ),
                const SizedBox(height: 8),
                TextFormField(
                  controller: dateCtrl,
                  decoration: const InputDecoration(
                    labelText: 'Estimated Delivery (YYYY-MM-DD)',
                  ),
                  validator: (v) =>
                      v == null || v.trim().isEmpty ? 'Required' : null,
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
    );

    if (created == true) {
      try {
        final shipment =
            await widget.sessionController.apiService.createShipment(
          purchaseOrderId: order.id,
          carrierName: carrierCtrl.text.trim(),
          trackingNumber: trackingCtrl.text.trim(),
          deliveryAddress: addressCtrl.text.trim(),
          estimatedDeliveryDate: dateCtrl.text.trim(),
        );
        if (!mounted) return;
        showFeedback(
          context,
          'Shipment #${shipment.id} created (${shipment.status})',
        );
        setState(_reload);
      } catch (e) {
        if (!mounted) return;
        showFeedback(context, e.toString());
      }
    }

    carrierCtrl.dispose();
    trackingCtrl.dispose();
    addressCtrl.dispose();
    dateCtrl.dispose();
  }

  List<Widget> _buildActions(PurchaseOrderItem order) {
    final api = widget.sessionController.apiService;
    final buttons = <Widget>[];

    if (order.status == 'CREATED') {
      buttons.add(
        FilledButton.tonalIcon(
          onPressed: () =>
              _runOrderAction(() => api.confirmOrder(order.id), 'Confirmed'),
          icon: const Icon(Icons.check_circle_outline, size: 18),
          label: const Text('Confirm'),
        ),
      );
    }

    if (order.status == 'CONFIRMED') {
      buttons.add(
        FilledButton.tonalIcon(
          onPressed: () =>
              _runOrderAction(() => api.shipOrder(order.id), 'Shipped'),
          icon: const Icon(Icons.local_shipping_outlined, size: 18),
          label: const Text('Ship'),
        ),
      );
      buttons.add(
        OutlinedButton.icon(
          onPressed: () => _showCreateShipmentDialog(order),
          icon: const Icon(Icons.add_box_outlined, size: 18),
          label: const Text('Create Shipment'),
        ),
      );
    }

    if (order.status == 'SHIPPED') {
      buttons.add(
        FilledButton.icon(
          onPressed: () => _runOrderAction(
            () => api.deliverOrder(order.id),
            'Delivered (GRN posted)',
          ),
          icon: const Icon(Icons.inventory_2_outlined, size: 18),
          label: const Text('Deliver (GRN)'),
        ),
      );
    }

    if (order.status != 'CANCELLED') {
      buttons.add(
        OutlinedButton.icon(
          onPressed: () => _showPayDialog(order),
          icon: const Icon(Icons.payments_outlined, size: 18),
          label: const Text('Pay'),
        ),
      );
    }

    if (order.status == 'CREATED' || order.status == 'CONFIRMED') {
      buttons.add(
        TextButton.icon(
          onPressed: () =>
              _runOrderAction(() => api.cancelOrder(order.id), 'Cancelled'),
          icon: const Icon(Icons.cancel_outlined, size: 18),
          label: const Text('Cancel'),
        ),
      );
    }

    return buttons;
  }

  @override
  Widget build(BuildContext context) {
    return FutureBuilder<List<PurchaseOrderItem>>(
      future: _future,
      builder: (context, snapshot) {
        if (snapshot.connectionState == ConnectionState.waiting &&
            !snapshot.hasData) {
          return const Center(child: CircularProgressIndicator());
        }
        if (snapshot.hasError) {
          return ErrorRetryView(
            message: snapshot.error.toString(),
            onRetry: () => setState(_reload),
          );
        }

        final orders = snapshot.data ?? const [];

        return RefreshIndicator(
          onRefresh: () async {
            setState(_reload);
            await _future;
          },
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              Row(
                children: [
                  Expanded(
                    child: Text(
                      'Purchase Orders',
                      style: Theme.of(context).textTheme.headlineSmall,
                    ),
                  ),
                  IconButton(
                    tooltip: 'Refresh orders',
                    onPressed: () => setState(_reload),
                    icon: const Icon(Icons.refresh),
                  ),
                ],
              ),
              const SizedBox(height: 12),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: _statuses
                    .map(
                      (status) => ChoiceChip(
                        label: Text(status),
                        selected: _statusFilter == status,
                        onSelected: (_) => setState(() {
                          _statusFilter = status;
                          _reload();
                        }),
                      ),
                    )
                    .toList(),
              ),
              const SizedBox(height: 16),
              if (orders.isEmpty)
                const Card(
                  child: Padding(
                    padding: EdgeInsets.all(24),
                    child: Text('No purchase orders match this filter.'),
                  ),
                )
              else
                ...orders.map(
                  (order) => Card(
                    margin: const EdgeInsets.only(bottom: 12),
                    child: Padding(
                      padding: const EdgeInsets.all(14),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.start,
                        children: [
                          Row(
                            children: [
                              Expanded(
                                child: Text(
                                  order.orderNumber,
                                  style: Theme.of(context)
                                      .textTheme
                                      .titleMedium
                                      ?.copyWith(fontWeight: FontWeight.w600),
                                ),
                              ),
                              Chip(label: Text(order.status)),
                            ],
                          ),
                          const SizedBox(height: 6),
                          Text(
                            'Qty ${order.orderedQuantity} × \$${order.agreedUnitPrice.toStringAsFixed(2)} • Total \$${order.totalAmount.toStringAsFixed(2)} • ETA ${order.expectedDeliveryDate}',
                          ),
                          const SizedBox(height: 10),
                          Wrap(
                            spacing: 8,
                            runSpacing: 8,
                            children: _buildActions(order),
                          ),
                        ],
                      ),
                    ),
                  ),
                ),
            ],
          ),
        );
      },
    );
  }
}
