import 'package:flutter/material.dart';

import '../../models/tradeflow_models.dart';
import '../../state/session_controller.dart';

class CopilotTab extends StatefulWidget {
  const CopilotTab({super.key, required this.sessionController});

  final SessionController sessionController;

  @override
  State<CopilotTab> createState() => _CopilotTabState();
}

class _CopilotTabState extends State<CopilotTab> {
  final _questionController = TextEditingController();
  final List<CopilotAnswer> _history = [];
  bool _loading = false;
  String? _error;

  @override
  void dispose() {
    _questionController.dispose();
    super.dispose();
  }

  Future<void> _ask() async {
    final q = _questionController.text.trim();
    if (q.isEmpty || _loading) return;
    setState(() {
      _loading = true;
      _error = null;
    });
    try {
      final answer = await widget.sessionController.apiService.askCopilot(q);
      if (!mounted) return;
      setState(() {
        _history.insert(0, answer);
        _questionController.clear();
      });
    } catch (e) {
      if (!mounted) return;
      setState(() => _error = e.toString());
    } finally {
      if (mounted) setState(() => _loading = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.all(16),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text(
            'TradeFlow AI Copilot',
            style: Theme.of(context).textTheme.headlineSmall,
          ),
          const SizedBox(height: 4),
          Text(
            'Ask grounded operational questions about inventory, open RFQs, and purchase orders.',
            style: Theme.of(context).textTheme.bodySmall,
          ),
          const SizedBox(height: 12),
          Row(
            children: [
              Expanded(
                child: TextField(
                  controller: _questionController,
                  decoration: const InputDecoration(
                    labelText:
                        'e.g. Which items are low stock and what orders are open?',
                    border: OutlineInputBorder(),
                  ),
                  onSubmitted: (_) => _ask(),
                ),
              ),
              const SizedBox(width: 8),
              FilledButton.icon(
                onPressed: _loading ? null : _ask,
                icon: _loading
                    ? const SizedBox(
                        width: 16,
                        height: 16,
                        child: CircularProgressIndicator(strokeWidth: 2),
                      )
                    : const Icon(Icons.auto_awesome),
                label: const Text('Ask'),
              ),
            ],
          ),
          const SizedBox(height: 8),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              ActionChip(
                label: const Text('Low stock items?'),
                onPressed: () {
                  _questionController.text =
                      'Which inventory items are low stock or out of stock?';
                  _ask();
                },
              ),
              ActionChip(
                label: const Text('Open PO status?'),
                onPressed: () {
                  _questionController.text =
                      'Summarize our active purchase orders and delivery schedule.';
                  _ask();
                },
              ),
            ],
          ),
          if (_error != null) ...[
            const SizedBox(height: 8),
            Text(
              _error!,
              style: TextStyle(color: Theme.of(context).colorScheme.error),
            ),
          ],
          const SizedBox(height: 12),
          Expanded(
            child: _history.isEmpty
                ? const Center(
                    child: Text('Ask TradeFlow AI Copilot to get started.'),
                  )
                : ListView.builder(
                    itemCount: _history.length,
                    itemBuilder: (context, index) {
                      final item = _history[index];
                      return Card(
                        margin: const EdgeInsets.only(bottom: 12),
                        child: Padding(
                          padding: const EdgeInsets.all(14),
                          child: Column(
                            crossAxisAlignment: CrossAxisAlignment.start,
                            children: [
                              Text(
                                'Q: ${item.question}',
                                style: const TextStyle(
                                  fontWeight: FontWeight.w600,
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
        ],
      ),
    );
  }
}
