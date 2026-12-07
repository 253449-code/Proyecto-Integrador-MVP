package com.upchiapas.misprestamos.core.navigation

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Login : Screen("login")
    data object Register : Screen("register")
    data object LenderLoans : Screen("lender_loans")
    data object BorrowerLoans : Screen("borrower_loans")
    data object LoanForm : Screen("loan_form?loanId={loanId}") {
        fun createRoute(loanId: String? = null): String {
            return if (loanId.isNullOrBlank()) "loan_form" else "loan_form?loanId=$loanId"
        }
    }
    data object LoanDetail : Screen("loan_detail/{loanId}") {
        fun createRoute(loanId: String): String = "loan_detail/$loanId"
    }
    data object Extensions : Screen("extensions")
    data object History : Screen("history")
    data object Catalog : Screen("catalog")
    data object Contact : Screen("contact")
}
