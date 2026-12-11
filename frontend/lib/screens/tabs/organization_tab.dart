import 'package:flutter/material.dart';

import '../../models/tradeflow_models.dart';
import '../../state/session_controller.dart';
import 'shared_widgets.dart';

class OrganizationTab extends StatefulWidget {
  const OrganizationTab({super.key, required this.sessionController});

  final SessionController sessionController;

  @override
  State<OrganizationTab> createState() => _OrganizationTabState();
}

class _OrganizationTabState extends State<OrganizationTab> {
  Future<_OrganizationData>? _future;
  int? _loadedOrgId;

  @override
  void initState() {
    super.initState();
    _reload();
  }

  @override
  void didUpdateWidget(covariant OrganizationTab oldWidget) {
    super.didUpdateWidget(oldWidget);
    final orgId = widget.sessionController.activeOrganization?.organizationId;
    if (orgId != _loadedOrgId) {
      _reload();
    }
  }

  void _reload() {
    final orgId = widget.sessionController.activeOrganization?.organizationId;
    _loadedOrgId = orgId;
    _future = _loadData(orgId);
  }

  Future<_OrganizationData> _loadData(int? orgId) async {
    final api = widget.sessionController.apiService;

    Future<T?> safeCall<T>(Future<T> Function() call) async {
      try {
        return await call();
      } catch (_) {
        return null;
      }
    }

    final myMemberships = await safeCall(() => api.getMyMemberships()) ?? [];
    if (orgId == null) {
      return _OrganizationData(
        myMemberships: myMemberships,
        orgMemberships: const [],
        suppliers: const [],
        relationships: const [],
      );
    }

    final results = await Future.wait([
      safeCall(() => api.getOrganizationMemberships(orgId)),
      safeCall(() => api.getOrganizationSuppliers(orgId)),
      safeCall(() => api.getBuyerRelationships(orgId)),
    ]);

    return _OrganizationData(
      myMemberships: myMemberships,
      orgMemberships: (results[0] as List<MembershipItem>?) ?? const [],
      suppliers: (results[1] as List<SupplierItem>?) ?? const [],
      relationships: (results[2] as List<RelationshipItem>?) ?? const [],
    );
  }

  Future<void> _acceptInvitation(int membershipId) async {
    try {
      await widget.sessionController.apiService
          .acceptMembershipInvitation(membershipId);
      await widget.sessionController.refreshOrganizations();
      if (!mounted) return;
      showFeedback(context, 'Invitation accepted.');
      setState(_reload);
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
    }
  }

  Future<void> _showInviteMemberDialog() async {
    final formKey = GlobalKey<FormState>();
    final emailCtrl = TextEditingController();
    var role = 'MEMBER';
    var hasBuyer = true;
    var hasSupplier = false;

    final invited = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => StatefulBuilder(
        builder: (context, setDialogState) => AlertDialog(
          title: const Text('Invite Organization Member'),
          content: Form(
            key: formKey,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                TextFormField(
                  controller: emailCtrl,
                  decoration: const InputDecoration(labelText: 'User Email'),
                  validator: (v) => v == null || !v.contains('@')
                      ? 'Enter a valid email'
                      : null,
                ),
                const SizedBox(height: 10),
                DropdownButtonFormField<String>(
                  initialValue: role,
                  decoration: const InputDecoration(
                    labelText: 'Membership Role',
                    border: OutlineInputBorder(),
                  ),
                  items: const [
                    DropdownMenuItem(value: 'ADMIN', child: Text('ADMIN')),
                    DropdownMenuItem(value: 'MANAGER', child: Text('MANAGER')),
                    DropdownMenuItem(value: 'MEMBER', child: Text('MEMBER')),
                  ],
                  onChanged: (value) {
                    if (value != null) {
                      setDialogState(() => role = value);
                    }
                  },
                ),
                const SizedBox(height: 8),
                CheckboxListTile(
                  value: hasBuyer,
                  title: const Text('BUYER capability'),
                  onChanged: (v) => setDialogState(() => hasBuyer = v ?? false),
                ),
                CheckboxListTile(
                  value: hasSupplier,
                  title: const Text('SUPPLIER capability'),
                  onChanged: (v) =>
                      setDialogState(() => hasSupplier = v ?? false),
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
              child: const Text('Send Invite'),
            ),
          ],
        ),
      ),
    );

    if (invited == true) {
      final capabilities = <String>[
        if (hasBuyer) 'BUYER',
        if (hasSupplier) 'SUPPLIER',
      ];
      try {
        await widget.sessionController.apiService.inviteMember(
          email: emailCtrl.text.trim(),
          membershipRole: role,
          capabilities: capabilities,
        );
        if (!mounted) return;
        showFeedback(context, 'Invitation sent to ${emailCtrl.text.trim()}');
        setState(_reload);
      } catch (e) {
        if (!mounted) return;
        showFeedback(context, e.toString());
      }
    }

    emailCtrl.dispose();
  }

  Future<void> _toggleCapability(
    OrganizationSummary org,
    String capability,
    bool currentlyEnabled,
  ) async {
    try {
      await widget.sessionController.apiService.updateOrganizationCapability(
        organizationId: org.organizationId,
        capability: capability,
        action: currentlyEnabled ? 'DISABLE' : 'ENABLE',
        reason: 'Updated from TradeFlow dashboard',
      );
      await widget.sessionController.refreshOrganizations();
      if (!mounted) return;
      showFeedback(
        context,
        '$capability ${currentlyEnabled ? 'disabled' : 'enabled'} for ${org.name}',
      );
      setState(_reload);
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
    }
  }

  Future<void> _showAddSupplierDialog() async {
    final formKey = GlobalKey<FormState>();
    final nameCtrl = TextEditingController();
    final emailCtrl = TextEditingController();
    final phoneCtrl = TextEditingController();
    final addressCtrl = TextEditingController();

    final created = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('Add Supplier'),
        content: Form(
          key: formKey,
          child: SingleChildScrollView(
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                TextFormField(
                  controller: nameCtrl,
                  decoration: const InputDecoration(labelText: 'Supplier Name'),
                  validator: (v) =>
                      v == null || v.trim().isEmpty ? 'Required' : null,
                ),
                const SizedBox(height: 8),
                TextFormField(
                  controller: emailCtrl,
                  decoration: const InputDecoration(labelText: 'Email'),
                  validator: (v) => v == null || !v.contains('@')
                      ? 'Valid email required'
                      : null,
                ),
                const SizedBox(height: 8),
                TextFormField(
                  controller: phoneCtrl,
                  decoration:
                      const InputDecoration(labelText: 'Phone (optional)'),
                ),
                const SizedBox(height: 8),
                TextFormField(
                  controller: addressCtrl,
                  decoration:
                      const InputDecoration(labelText: 'Address (optional)'),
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
            child: const Text('Save'),
          ),
        ],
      ),
    );

    if (created == true) {
      try {
        final supplier =
            await widget.sessionController.apiService.createSupplier(
          name: nameCtrl.text.trim(),
          email: emailCtrl.text.trim(),
          phone: phoneCtrl.text.trim().isEmpty ? null : phoneCtrl.text.trim(),
          address:
              addressCtrl.text.trim().isEmpty ? null : addressCtrl.text.trim(),
        );
        if (!mounted) return;
        showFeedback(context, 'Supplier "${supplier.name}" created');
        setState(_reload);
      } catch (e) {
        if (!mounted) return;
        showFeedback(context, e.toString());
      }
    }

    nameCtrl.dispose();
    emailCtrl.dispose();
    phoneCtrl.dispose();
    addressCtrl.dispose();
  }

  Future<void> _showCreateRelationshipDialog(
    List<SupplierItem> suppliers,
  ) async {
    int? selectedSupplierId = suppliers.isNotEmpty ? suppliers.first.id : null;
    final idCtrl = TextEditingController(
      text: selectedSupplierId?.toString() ?? '',
    );

    final created = await showDialog<bool>(
      context: context,
      builder: (dialogContext) => AlertDialog(
        title: const Text('New Buyer-Supplier Relationship'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            if (suppliers.isNotEmpty)
              DropdownButtonFormField<int>(
                initialValue: selectedSupplierId,
                decoration: const InputDecoration(
                  labelText: 'Select Supplier',
                  border: OutlineInputBorder(),
                ),
                items: suppliers
                    .map(
                      (s) => DropdownMenuItem(
                        value: s.id,
                        child: Text('${s.name} (#${s.id})'),
                      ),
                    )
                    .toList(),
                onChanged: (value) {
                  selectedSupplierId = value;
                  if (value != null) {
                    idCtrl.text = value.toString();
                  }
                },
              ),
            const SizedBox(height: 10),
            TextField(
              controller: idCtrl,
              keyboardType: TextInputType.number,
              decoration: const InputDecoration(
                labelText: 'Supplier ID',
                border: OutlineInputBorder(),
              ),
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
            child: const Text('Connect'),
          ),
        ],
      ),
    );

    if (created == true) {
      final parsedId = int.tryParse(idCtrl.text.trim());
      if (parsedId == null) {
        if (mounted) {
          showFeedback(context, 'Enter a valid numeric supplier ID.');
        }
      } else {
        try {
          final rel = await widget.sessionController.apiService
              .createRelationship(parsedId);
          if (!mounted) return;
          showFeedback(
            context,
            'Relationship #${rel.id} created (${rel.status})',
          );
          setState(_reload);
        } catch (e) {
          if (!mounted) return;
          showFeedback(context, e.toString());
        }
      }
    }

    idCtrl.dispose();
  }

  Future<void> _updateMembershipStatus(
    MembershipItem member, {
    required bool suspend,
  }) async {
    try {
      final api = widget.sessionController.apiService;
      if (suspend) {
        await api.suspendMembership(member.membershipId);
      } else {
        await api.activateMembership(member.membershipId);
      }
      if (!mounted) return;
      showFeedback(
        context,
        '${member.userEmail} ${suspend ? 'suspended' : 'activated'}',
      );
      setState(_reload);
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
    }
  }

  Future<void> _updateRelationship(
    RelationshipItem relationship, {
    required bool approve,
  }) async {
    try {
      final api = widget.sessionController.apiService;
      final updated = approve
          ? await api.approveRelationship(relationship.id)
          : await api.rejectRelationship(relationship.id);
      if (!mounted) return;
      showFeedback(
        context,
        'Relationship #${updated.id} updated (${updated.status})',
      );
      setState(_reload);
    } catch (e) {
      if (!mounted) return;
      showFeedback(context, e.toString());
    }
  }

  @override
  Widget build(BuildContext context) {
    final org = widget.sessionController.activeOrganization;

    return FutureBuilder<_OrganizationData>(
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

        final data = snapshot.data!;
        final pendingInvites = data.myMemberships
            .where((m) => m.status == 'INVITED' || m.status == 'PENDING')
            .toList();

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
                      org == null
                          ? 'Organizations & Invitations'
                          : '${org.name} • Organization',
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
              if (pendingInvites.isNotEmpty) ...[
                const SizedBox(height: 16),
                Text(
                  'Pending Invitations',
                  style: Theme.of(context).textTheme.titleMedium,
                ),
                const SizedBox(height: 8),
                ...pendingInvites.map(
                  (invite) => Card(
                    child: ListTile(
                      title: Text(invite.organizationName),
                      subtitle: Text(
                        'Role: ${invite.membershipRole} • Status: ${invite.status}',
                      ),
                      trailing: FilledButton(
                        onPressed: () =>
                            _acceptInvitation(invite.membershipId),
                        child: const Text('Accept'),
                      ),
                    ),
                  ),
                ),
              ],
              if (org != null) ...[
                const SizedBox(height: 16),
                Card(
                  child: Padding(
                    padding: const EdgeInsets.all(14),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Text(
                          'Organization Capabilities',
                          style: Theme.of(context).textTheme.titleMedium,
                        ),
                        const SizedBox(height: 4),
                        Text(
                          '${org.businessEmail} • Your Role: ${org.membershipRole}',
                          style: Theme.of(context).textTheme.bodySmall,
                        ),
                        const SizedBox(height: 10),
                        Wrap(
                          spacing: 8,
                          runSpacing: 8,
                          children: ['BUYER', 'SUPPLIER'].map((cap) {
                            final enabled =
                                org.organizationCapabilities.contains(cap);
                            return FilterChip(
                              label: Text('$cap ${enabled ? '(ON)' : '(OFF)'}'),
                              selected: enabled,
                              onSelected: (_) =>
                                  _toggleCapability(org, cap, enabled),
                            );
                          }).toList(),
                        ),
                      ],
                    ),
                  ),
                ),
                const SizedBox(height: 16),
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        'Members (${data.orgMemberships.length})',
                        style: Theme.of(context).textTheme.titleMedium,
                      ),
                    ),
                    FilledButton.tonalIcon(
                      onPressed: _showInviteMemberDialog,
                      icon: const Icon(Icons.person_add_alt_1),
                      label: const Text('Invite'),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                if (data.orgMemberships.isEmpty)
                  const Card(
                    child: Padding(
                      padding: EdgeInsets.all(16),
                      child: Text('No member records visible for your role.'),
                    ),
                  )
                else
                  ...data.orgMemberships.map(
                    (m) => Card(
                      margin: const EdgeInsets.only(bottom: 8),
                      child: ListTile(
                        title: Text(
                          '${m.userName.isEmpty ? m.userEmail : m.userName} (${m.membershipRole})',
                        ),
                        subtitle: Text(
                          '${m.userEmail} • ${m.status} • Caps: ${m.capabilities.join(', ')}',
                        ),
                        trailing: m.membershipRole == 'OWNER'
                            ? const Chip(label: Text('OWNER'))
                            : m.status == 'SUSPENDED'
                                ? TextButton(
                                    onPressed: () => _updateMembershipStatus(
                                      m,
                                      suspend: false,
                                    ),
                                    child: const Text('Activate'),
                                  )
                                : TextButton(
                                    onPressed: () => _updateMembershipStatus(
                                      m,
                                      suspend: true,
                                    ),
                                    child: const Text('Suspend'),
                                  ),
                      ),
                    ),
                  ),
                const SizedBox(height: 16),
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        'Suppliers (${data.suppliers.length})',
                        style: Theme.of(context).textTheme.titleMedium,
                      ),
                    ),
                    FilledButton.tonalIcon(
                      onPressed: _showAddSupplierDialog,
                      icon: const Icon(Icons.storefront_outlined),
                      label: const Text('Add Supplier'),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                if (data.suppliers.isEmpty)
                  const Card(
                    child: Padding(
                      padding: EdgeInsets.all(16),
                      child: Text('No suppliers registered yet.'),
                    ),
                  )
                else
                  ...data.suppliers.map(
                    (s) => Card(
                      margin: const EdgeInsets.only(bottom: 8),
                      child: ListTile(
                        leading: CircleAvatar(child: Text('#${s.id}')),
                        title: Text(s.name),
                        subtitle: Text(
                          '${s.email}${s.phone != null ? ' • ${s.phone}' : ''}',
                        ),
                      ),
                    ),
                  ),
                const SizedBox(height: 16),
                Row(
                  children: [
                    Expanded(
                      child: Text(
                        'Buyer–Supplier Relationships (${data.relationships.length})',
                        style: Theme.of(context).textTheme.titleMedium,
                      ),
                    ),
                    FilledButton.tonalIcon(
                      onPressed: () =>
                          _showCreateRelationshipDialog(data.suppliers),
                      icon: const Icon(Icons.handshake_outlined),
                      label: const Text('Connect'),
                    ),
                  ],
                ),
                const SizedBox(height: 8),
                if (data.relationships.isEmpty)
                  const Card(
                    child: Padding(
                      padding: EdgeInsets.all(16),
                      child: Text('No supplier relationships yet.'),
                    ),
                  )
                else
                  ...data.relationships.map(
                    (r) => Card(
                      margin: const EdgeInsets.only(bottom: 8),
                      child: ListTile(
                        title: Text(
                          '${r.buyerOrganizationName} ↔ ${r.supplierName}',
                        ),
                        subtitle: Text('Status: ${r.status}'),
                        trailing: r.status == 'PENDING'
                            ? Wrap(
                                spacing: 4,
                                children: [
                                  TextButton(
                                    onPressed: () =>
                                        _updateRelationship(r, approve: true),
                                    child: const Text('Approve'),
                                  ),
                                  TextButton(
                                    onPressed: () =>
                                        _updateRelationship(r, approve: false),
                                    child: const Text('Reject'),
                                  ),
                                ],
                              )
                            : Chip(label: Text(r.status)),
                      ),
                    ),
                  ),
              ],
            ],
          ),
        );
      },
    );
  }
}

class _OrganizationData {
  const _OrganizationData({
    required this.myMemberships,
    required this.orgMemberships,
    required this.suppliers,
    required this.relationships,
  });

  final List<MembershipItem> myMemberships;
  final List<MembershipItem> orgMemberships;
  final List<SupplierItem> suppliers;
  final List<RelationshipItem> relationships;
}
