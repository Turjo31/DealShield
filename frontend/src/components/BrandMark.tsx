import { Link } from "react-router-dom";

function BrandMark() {
  return (
    <Link aria-label="DealShield home" className="brand" to="/login">
      <span aria-hidden="true" className="brand-icon">
        <svg fill="none" viewBox="0 0 32 32">
          <path
            d="M16 3.5 26 7v7.2c0 6.1-4.1 11.6-10 14.3C10.1 25.8 6 20.3 6 14.2V7l10-3.5Z"
            stroke="currentColor"
            strokeLinejoin="round"
            strokeWidth="2"
          />
          <path
            d="m11.8 15.8 2.8 2.8 5.8-6.1"
            stroke="currentColor"
            strokeLinecap="round"
            strokeLinejoin="round"
            strokeWidth="2"
          />
        </svg>
      </span>
      <span>
        Deal<span className="brand-light">Shield</span>
      </span>
    </Link>
  );
}

export default BrandMark;
