import 'package:flutter/foundation.dart';

import '../models/tradeflow_models.dart';
import '../services/api_client.dart';
import '../services/tradeflow_api_service.dart';

class SessionController extends ChangeNotifier {
  SessionController({required this.apiService});

  final TradeFlowApiService apiService;

  AuthSession? session;
  List<OrganizationSummary> organizations = const [];
  OrganizationSummary? activeOrganization;
  bool isBusy = false;
  String? errorMessage;

  bool get isAuthenticated => session != null;

  ApiClient get client => apiService.client;

  Future<bool> login({
    required String email,
    required String password,
  }) async {
    return _runAuth(() async {
      final result = await apiService.login(email: email, password: password);
      _applySession(result);
      await refreshOrganizations();
    });
  }

  Future<bool> register({
    required String fullName,
    required String email,
    required String password,
    required String role,
  }) async {
    return _runAuth(() async {
      final result = await apiService.register(
        fullName: fullName,
        email: email,
        password: password,
        role: role,
      );
      _applySession(result);
      await refreshOrganizations();
    });
  }

  Future<void> refreshOrganizations() async {
    if (!isAuthenticated) {
      return;
    }
    final list = await apiService.getMyOrganizations();
    organizations = list;
    if (list.isEmpty) {
      activeOrganization = null;
      apiService.client.activeOrganizationId = null;
    } else if (activeOrganization == null ||
        !list.any(
          (o) => o.organizationId == activeOrganization!.organizationId,
        )) {
      selectOrganization(list.first);
    }
    notifyListeners();
  }

  Future<bool> onboardOrganization({
    required String name,
    required String businessEmail,
    String? phone,
    String? address,
    required List<String> capabilities,
  }) async {
    return _runAuth(() async {
      await apiService.onboardOrganization(
        name: name,
        businessEmail: businessEmail,
        phone: phone,
        address: address,
        capabilities: capabilities,
      );
      await refreshOrganizations();
    });
  }

  void selectOrganization(OrganizationSummary org) {
    activeOrganization = org;
    apiService.client.activeOrganizationId = org.organizationId;
    notifyListeners();
  }

  void logout() {
    session = null;
    organizations = const [];
    activeOrganization = null;
    errorMessage = null;
    apiService.client.accessToken = null;
    apiService.client.activeOrganizationId = null;
    notifyListeners();
  }

  void clearError() {
    errorMessage = null;
    notifyListeners();
  }

  void _applySession(AuthSession newSession) {
    session = newSession;
    apiService.client.accessToken = newSession.accessToken;
  }

  Future<bool> _runAuth(Future<void> Function() action) async {
    isBusy = true;
    errorMessage = null;
    notifyListeners();
    try {
      await action();
      return true;
    } catch (error) {
      errorMessage = error.toString();
      return false;
    } finally {
      isBusy = false;
      notifyListeners();
    }
  }
}
