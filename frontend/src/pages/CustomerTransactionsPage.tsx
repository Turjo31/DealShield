import { useCallback, useEffect, useState } from "react";
import { getCustomerTransactions, type Transaction } from "../api/commerce";
import DashboardLayout from "../components/DashboardLayout";

function CustomerTransactionsPage() {
  const [transactions, setTransactions] = useState<Transaction[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState("");

  const refresh = useCallback(async () => {
    setError("");
    try {
      setTransactions(await getCustomerTransactions());
    } catch (loadError) {
      setError(loadError instanceof Error ? loadError.message : "Transactions could not be loaded.");
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  return (
    <DashboardLayout role="CUSTOMER">
      <main className="dashboard-main workflow-main">
        <section className="dashboard-welcome">
          <div>
            <span className="dashboard-eyebrow">Customer workspace</span>
            <h1>Transactions</h1>
            <p>View your payment activity and its current sandbox status.</p>
          </div>
          <span aria-hidden="true" className="dashboard-welcome-mark">DS</span>
        </section>
        <p className="form-notice workflow-disclaimer">
          Every payment shown here is simulated. This page does not show real charges,
          held funds, or payouts.
        </p>
        {error && (
          <div className="dashboard-error-state">
            <p className="form-notice form-notice-error" role="alert">{error}</p>
            <button className="secondary-button" onClick={() => void refresh()} type="button">Try again</button>
          </div>
        )}
        {isLoading ? (
          <p aria-live="polite" className="dashboard-loading" role="status">Loading transactions...</p>
        ) : !error && transactions.length === 0 ? (
          <section className="dashboard-card"><p className="workflow-empty">You have no transactions yet.</p></section>
        ) : !error ? (
          <section className="dashboard-card">
            <div className="workflow-table-scroll">
              <table className="workflow-table">
                <thead>
                  <tr><th scope="col">Transaction</th><th scope="col">Payment request</th><th scope="col">Amount</th><th scope="col">Commission</th><th scope="col">You paid</th><th scope="col">Method</th><th scope="col">Status</th><th scope="col">Created</th></tr>
                </thead>
                <tbody>
                  {transactions.map((transaction) => (
                    <tr key={transaction.id}>
                      <td>#{transaction.id}</td>
                      <td>#{transaction.paymentRequestId}</td>
                      <td>{transaction.amount.toFixed(2)} {transaction.currency}</td>
                      <td>{transaction.commissionAmount.toFixed(2)} {transaction.currency}</td>
                      <td>{transaction.customerChargeAmount.toFixed(2)} {transaction.currency}</td>
                      <td>{transaction.paymentMethod ?? "N/A"}</td>
                      <td><span className={`workflow-status workflow-status-${transaction.status.toLowerCase()}`}>{transaction.status}</span></td>
                      <td>{new Date(transaction.createdAt).toLocaleString()}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </section>
        ) : null}
      </main>
    </DashboardLayout>
  );
}

export default CustomerTransactionsPage;
