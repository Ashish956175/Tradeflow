import 'package:flutter/material.dart';

import '../../models/tradeflow_models.dart';
import '../../state/session_controller.dart';
import 'shared_widgets.dart';

class FinanceLogisticsTab extends StatefulWidget {
  const FinanceLogisticsTab({super.key, required this.sessionController});

  final SessionController sessionController;

  @override
  State<FinanceLogisticsTab> createState() => _FinanceLogisticsTabState();
}

class _FinanceLogisticsTabState extends State<FinanceLogisticsTab> {
  static const List<String> _paymentStatuses = [
    'ALL',
    'PENDING',
    'COMPLETED',
    'FAILED',
    'REFUNDED',
  ];

  static const List<String> _shipmentStatuses = [
    'ALL',
    'CREATED',
    'PICKED_UP',
    'IN_TRANSIT',
    'DELIVERED',
    'CANCELLED',
  ];

  int _sectionIndex = 0;
  String _paymentFilter = 'ALL';
  String _shipmentFilter = 'ALL';
  Future<List<PaymentItem>>? _paymentsFuture;
  Future<List<ShipmentItem>>? _shipmentsFuture;
  int? _loadedOrgId;

  @override
  void initState() {
    super.initState();
    _reload();
  }

  @override
  void didUpdateWidget(covariant FinanceLogisticsTab oldWidget) {
    super.didUpdateWidget(oldWidget);
    final orgId = widget.sessionController.activeOrganization?.organizationId;
    if (orgId != _loadedOrgId) {
      _reload();
    }
  }

  void _reload() {
    _loadedOrgId = widget.sessionController.activeOrganization?.organizationId;
    _paymentsFuture =
        widget.sessionController.apiService.getOrganizationPayments(
      status: _paymentFilter == 'ALL' ? null : _paymentFilter,
    );
    _shipmentsFuture =
        widget.sessionController.apiService.getOrganizationShipments(
      status: _shipmentFilter == 'ALL' ? null : _shipmentFilter,
    );
  }

  Future<void> _showRefundsDialog(PaymentItem payment) async {
    await showDialog<void>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: Text('Refunds for Payment #${payment.id}'),
        content: SizedBox(
          width: 440,
          child: FutureBuilder<List<RefundItem>>(
            future: widget.sessionController.apiService
                .getRefundsByPayment(payment.id),
            builder: (context, snapshot) {
              if (snapshot.connectionState == ConnectionState.waiting) {
                return const SizedBox(
                  height: 120,
                  child: Center(child: CircularProgressIndicator()),
                );
              }
              if (snapshot.hasError) {
                return Text(snapshot.error.toString());
              }
              final refunds = snapshot.data ?? const [];
              if (refunds.isEmpty) {
                return const Text('No refunds requested for this payment.');
              }
              return Column(
                mainAxisSize: MainAxisSize.min,
                children: refunds
                    .map(
                      (r) => ListTile(
                        dense: true,
                        title: Text(
                          'Refund #${r.id} • \$${r.amount.toStringAsFixed(2)} (${r.status})',
                        ),
                        subtitle: Text(
                          r.failureReason == null
                              ? r.reason
                              : '${r.reason} • ${r.failureReason}',
                        ),
                      ),
                    )
                    .toList(),
              );
            },
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(),
            child: const Text('Close'),
          ),
        ],
      ),
    );
  }

  Future<void> _showRequestRefundDialog(PaymentItem payment) async {
    final formKey = GlobalKey<FormState>();
    final amountCtrl = TextEditingController(
      text: payment.amount.toStringAsFixed(2),
    );
    final reasonCtrl = TextEditingController();

    final submitted = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: Text('Request Refund for Payment #${payment.id}'),
        content: Form(
          key: formKey,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextFormField(
                controller: amountCtrl,
                keyboardType:
                    const TextInputType.numberWithOptions(decimal: true),
                decoration: const InputDecoration(labelText: 'Refund Amount'),
                validator: (v) {
                  final parsed = double.tryParse(v ?? '');
                  if (parsed == null || parsed < 0.01) {
                    return 'Amount must be >= 0.01';
                  }
                  return null;
                },
              ),
              const SizedBox(height: 8),
              TextFormField(
                controller: reasonCtrl,
                maxLines: 2,
                decoration: const InputDecoration(labelText: 'Reason'),
                validator: (v) =>
                    v == null || v.trim().isEmpty ? 'Required' : null,
              ),
            ],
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
            child: const Text('Submit'),
          ),
        ],
      ),
    );

    if (submitted == true) {
      try {
        final refund = await widget.sessionController.apiService.requestRefund(
          paymentId: payment.id,
          amount: double.parse(amountCtrl.text.trim()),
          reason: reasonCtrl.text.trim(),
        );
        if (!mounted) return;
        showFeedback(
          context,
          'Refund #${refund.id} requested (${refund.status})',
        );
        setState(_reload);
      } catch (e) {
        if (!mounted) return;
        showFeedback(context, e.toString());
      }
    }

    amountCtrl.dispose();
    reasonCtrl.dispose();
  }

  Future<void> _showUpdateShipmentStatusDialog(ShipmentItem shipment) async {
    const allowedStatuses = [
      'PICKED_UP',
      'IN_TRANSIT',
      'DELIVERED',
      'CANCELLED',
    ];
    var selectedStatus = allowedStatuses.contains(shipment.status)
        ? shipment.status
        : 'IN_TRANSIT';

    final confirmed = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: Text('Update Shipment #${shipment.id}'),
        content: DropdownButtonFormField<String>(
          initialValue: selectedStatus,
          decoration: const InputDecoration(
            labelText: 'New Status',
            border: OutlineInputBorder(),
          ),
          items: allowedStatuses
              .map((s) => DropdownMenuItem(value: s, child: Text(s)))
              .toList(),
          onChanged: (value) {
            if (value != null) {
              selectedStatus = value;
            }
          },
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(dialogContext).pop(false),
            child: const Text('Cancel'),
          ),
          FilledButton(
            onPressed: () => Navigator.of(dialogContext).pop(true),
            child: const Text('Update'),
          ),
        ],
      ),
    );

    if (confirmed != true) return;
    try {
      final updated =
          await widget.sessionController.apiService.updateShipmentStatus(
        shipmentId: shipment.id,
        status: selectedStatus,
      );
      if (!mounted) return;
      showFeedback(
        context,
        'Shipment #${updated.id} updated to ${updated.status}',
      );
      setState(_reload);
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
    }
  }

  Widget _buildPaymentsSection() {
    return FutureBuilder<List<PaymentItem>>(
      future: _paymentsFuture,
      builder: (context, snapshot) {
        if (snapshot.connectionState == ConnectionState.waiting &&
            !snapshot.hasData) {
          return const Padding(
            padding: EdgeInsets.all(32),
            child: Center(child: CircularProgressIndicator()),
          );
        }
        if (snapshot.hasError) {
          return ErrorRetryView(
            message: snapshot.error.toString(),
            onRetry: () => setState(_reload),
          );
        }
        final payments = snapshot.data ?? const [];
        return Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: _paymentStatuses
                  .map(
                    (status) => ChoiceChip(
                      label: Text(status),
                      selected: _paymentFilter == status,
                      onSelected: (_) => setState(() {
                        _paymentFilter = status;
                        _reload();
                      }),
                    ),
                  )
                  .toList(),
            ),
            const SizedBox(height: 16),
            if (payments.isEmpty)
              const Card(
                child: Padding(
                  padding: EdgeInsets.all(24),
                  child: Text('No payments found for this filter.'),
                ),
              )
            else
              ...payments.map(
                (p) => Card(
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
                                'Payment #${p.id} • PO #${p.purchaseOrderId}',
                                style: Theme.of(context)
                                    .textTheme
                                    .titleMedium
                                    ?.copyWith(fontWeight: FontWeight.w600),
                              ),
                            ),
                            Chip(label: Text(p.status)),
                          ],
                        ),
                        const SizedBox(height: 6),
                        Text(
                          '\$${p.amount.toStringAsFixed(2)} via ${p.paymentMethod}'
                          '${p.transactionReference != null ? ' • Ref: ${p.transactionReference}' : ''}',
                        ),
                        const SizedBox(height: 10),
                        Wrap(
                          spacing: 8,
                          runSpacing: 8,
                          children: [
                            OutlinedButton.icon(
                              onPressed: () => _showRefundsDialog(p),
                              icon: const Icon(Icons.history, size: 18),
                              label: const Text('View Refunds'),
                            ),
                            FilledButton.tonalIcon(
                              onPressed: () => _showRequestRefundDialog(p),
                              icon: const Icon(Icons.undo, size: 18),
                              label: const Text('Request Refund'),
                            ),
                          ],
                        ),
                      ],
                    ),
                  ),
                ),
              ),
          ],
        );
      },
    );
  }

  Widget _buildShipmentsSection() {
    return FutureBuilder<List<ShipmentItem>>(
      future: _shipmentsFuture,
      builder: (context, snapshot) {
        if (snapshot.connectionState == ConnectionState.waiting &&
            !snapshot.hasData) {
          return const Padding(
            padding: EdgeInsets.all(32),
            child: Center(child: CircularProgressIndicator()),
          );
        }
        if (snapshot.hasError) {
          return ErrorRetryView(
            message: snapshot.error.toString(),
            onRetry: () => setState(_reload),
          );
        }
        final shipments = snapshot.data ?? const [];
        return Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: _shipmentStatuses
                  .map(
                    (status) => ChoiceChip(
                      label: Text(status),
                      selected: _shipmentFilter == status,
                      onSelected: (_) => setState(() {
                        _shipmentFilter = status;
                        _reload();
                      }),
                    ),
                  )
                  .toList(),
            ),
            const SizedBox(height: 16),
            if (shipments.isEmpty)
              const Card(
                child: Padding(
                  padding: EdgeInsets.all(24),
                  child: Text('No shipments found for this filter.'),
                ),
              )
            else
              ...shipments.map(
                (s) => Card(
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
                                'Shipment #${s.id} • ${s.trackingNumber ?? 'No Tracking'}',
                                style: Theme.of(context)
                                    .textTheme
                                    .titleMedium
                                    ?.copyWith(fontWeight: FontWeight.w600),
                              ),
                            ),
                            Chip(label: Text(s.status)),
                          ],
                        ),
                        const SizedBox(height: 6),
                        Text(
                          'Carrier: ${s.carrierName ?? 'N/A'} • To: ${s.deliveryAddress}',
                        ),
                        if (s.estimatedDeliveryDate != null ||
                            s.actualDeliveryDate != null)
                          Text(
                            'ETA: ${s.estimatedDeliveryDate ?? '-'} • Delivered: ${s.actualDeliveryDate ?? '-'}',
                            style: Theme.of(context).textTheme.bodySmall,
                          ),
                        const SizedBox(height: 10),
                        FilledButton.tonalIcon(
                          onPressed: () => _showUpdateShipmentStatusDialog(s),
                          icon: const Icon(Icons.edit_location_alt_outlined,
                              size: 18),
                          label: const Text('Update Status'),
                        ),
                      ],
                    ),
                  ),
                ),
              ),
          ],
        );
      },
    );
  }

  @override
  Widget build(BuildContext context) {
    return RefreshIndicator(
      onRefresh: () async {
        setState(_reload);
      },
      child: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  'Finance & Logistics',
                  style: Theme.of(context).textTheme.headlineSmall,
                ),
              ),
              IconButton(
                tooltip: 'Refresh',
                onPressed: () => setState(_reload),
                icon: const Icon(Icons.refresh),
              ),
            ],
          ),
          const SizedBox(height: 12),
          SegmentedButton<int>(
            segments: const [
              ButtonSegment(
                value: 0,
                icon: Icon(Icons.payments_outlined),
                label: Text('Payments & Refunds'),
              ),
              ButtonSegment(
                value: 1,
                icon: Icon(Icons.local_shipping_outlined),
                label: Text('Shipments'),
              ),
            ],
            selected: {_sectionIndex},
            onSelectionChanged: (selection) => setState(() {
              _sectionIndex = selection.first;
            }),
          ),
          const SizedBox(height: 16),
          if (_sectionIndex == 0)
            _buildPaymentsSection()
          else
            _buildShipmentsSection(),
        ],
      ),
    );
  }
}
