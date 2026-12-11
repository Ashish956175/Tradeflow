import 'package:flutter/material.dart';

import 'config/app_config.dart';
import 'screens/dashboard_shell.dart';
import 'screens/login_screen.dart';
import 'screens/onboarding_screen.dart';
import 'services/api_client.dart';
import 'services/tradeflow_api_service.dart';
import 'state/session_controller.dart';

void main() {
  final client = ApiClient(baseUrl: AppConfig.apiBaseUrl);
  final apiService = TradeFlowApiService(client);
  final sessionController = SessionController(apiService: apiService);

  runApp(TradeFlowApp(sessionController: sessionController));
}

class TradeFlowApp extends StatelessWidget {
  const TradeFlowApp({
    super.key,
    required this.sessionController,
  });

  final SessionController sessionController;

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'TradeFlow',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF0F4C81)),
        useMaterial3: true,
      ),
      home: ListenableBuilder(
        listenable: sessionController,
        builder: (context, _) {
          if (!sessionController.isAuthenticated) {
            return LoginScreen(sessionController: sessionController);
          }
          if (sessionController.organizations.isEmpty) {
            return OnboardingScreen(sessionController: sessionController);
          }
          return DashboardShell(sessionController: sessionController);
        },
      ),
    );
  }
}
