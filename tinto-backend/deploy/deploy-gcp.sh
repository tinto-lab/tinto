#!/bin/bash
set -e

# Configuration
PROJECT_ID="tinto-499311"
REGION="europe-west1"
INSTANCE_NAME="tinto-db"
DB_NAME="tinto"
DB_USER="tinto"
BUCKET_NAME="tinto-vendor-photos-499311"
AR_REPO="tinto-backend"
SERVICE_NAME="tinto-backend"
SA_NAME="tinto-backend-sa"

echo "=== Setting active GCP project to $PROJECT_ID ==="
gcloud config set project $PROJECT_ID

echo "=== Enabling GCP APIs ==="
gcloud services enable \
  run.googleapis.com \
  sqladmin.googleapis.com \
  storage.googleapis.com \
  artifactregistry.googleapis.com \
  cloudbuild.googleapis.com \
  secretmanager.googleapis.com

echo "=== Setting up Google Cloud Storage Bucket ==="
if gsutil ls -b gs://$BUCKET_NAME >/dev/null 2>&1; then
  echo "Bucket gs://$BUCKET_NAME already exists."
else
  echo "Creating GCS Bucket: gs://$BUCKET_NAME..."
  gcloud storage buckets create gs://$BUCKET_NAME \
    --location=$REGION \
    --uniform-bucket-level-access
  
  echo "Configuring public read access on bucket..."
  gcloud storage buckets add-iam-policy-binding gs://$BUCKET_NAME \
    --member="allUsers" \
    --role="roles/storage.objectViewer"
fi

echo "=== Setting up Artifact Registry ==="
if gcloud artifacts repositories describe $AR_REPO --location=$REGION >/dev/null 2>&1; then
  echo "Artifact Registry repository $AR_REPO already exists."
else
  echo "Creating Artifact Registry repository: $AR_REPO..."
  gcloud artifacts repositories create $AR_REPO \
    --repository-format=docker \
    --location=$REGION \
    --description="Docker repository for Tinto backend"
fi

echo "=== Setting up Google Cloud SQL (PostgreSQL) ==="
DB_PASS=""
if gcloud sql instances describe $INSTANCE_NAME >/dev/null 2>&1; then
  echo "Cloud SQL instance $INSTANCE_NAME already exists."
else
  echo "Creating Cloud SQL instance (db-f1-micro) in $REGION..."
  # Generate a secure password for the database
  DB_PASS=$(openssl rand -base64 12)
  
  gcloud sql instances create $INSTANCE_NAME \
    --database-version=POSTGRES_18 \
    --tier=db-f1-micro \
    --edition=ENTERPRISE \
    --region=$REGION \
    --root-password=$DB_PASS
    
  echo "Creating database '$DB_NAME'..."
  gcloud sql databases create $DB_NAME --instance=$INSTANCE_NAME
  
  echo "Creating database user '$DB_USER'..."
  gcloud sql users create $DB_USER --instance=$INSTANCE_NAME --password=$DB_PASS
  
  echo "===================================================="
  echo "CRITICAL: Database created successfully!"
  echo "User: $DB_USER"
  echo "Password: $DB_PASS"
  echo "Please save these credentials securely."
  echo "===================================================="
fi

echo "=== Setting up IAM Service Account ==="
SA_EMAIL="${SA_NAME}@${PROJECT_ID}.iam.gserviceaccount.com"
if gcloud iam service-accounts describe $SA_EMAIL >/dev/null 2>&1; then
  echo "Service account $SA_EMAIL already exists."
else
  echo "Creating Service Account: $SA_NAME..."
  gcloud iam service-accounts create $SA_NAME \
    --description="Service account for Tinto Backend running on Cloud Run" \
    --display-name="Tinto Backend SA"
fi

echo "Waiting for service account propagation..."
sleep 15


echo "Binding Storage permissions to Service Account..."
gcloud storage buckets add-iam-policy-binding gs://$BUCKET_NAME \
  --member="serviceAccount:$SA_EMAIL" \
  --role="roles/storage.objectAdmin"

echo "Binding Cloud SQL Client permissions to Service Account..."
gcloud projects add-iam-policy-binding $PROJECT_ID \
  --member="serviceAccount:$SA_EMAIL" \
  --role="roles/cloudsql.client"

echo "Binding Secret Manager Secret Accessor permissions to Service Account..."
gcloud projects add-iam-policy-binding $PROJECT_ID \
  --member="serviceAccount:$SA_EMAIL" \
  --role="roles/secretmanager.secretAccessor"

echo "=== Setting up Secrets in Secret Manager ==="
setup_secret() {
  local secret_name="$1"
  local file_path="$2"
  
  if gcloud secrets describe "$secret_name" >/dev/null 2>&1; then
    echo "Secret $secret_name already exists."
  else
    echo "Creating Secret: $secret_name..."
    gcloud secrets create "$secret_name" --replication-policy="automatic"
    echo "Adding version from $file_path..."
    gcloud secrets versions add "$secret_name" --data-file="$file_path"
  fi
}

setup_secret "tinto-jwt-private-key" "src/main/resources/privateKey.pem"
setup_secret "tinto-jwt-public-key" "src/main/resources/publicKey.pem"
setup_secret "tinto-apple-private-key" "src/main/resources/AuthKey_QQG385K2V2.p8"

echo "=== Building container image via Cloud Build ==="
IMAGE_URL="${REGION}-docker.pkg.dev/${PROJECT_ID}/${AR_REPO}/${SERVICE_NAME}:latest"
cp Dockerfile.jvm Dockerfile
mv .dockerignore .dockerignore.bak || true
gcloud builds submit --tag $IMAGE_URL .
mv .dockerignore.bak .dockerignore || true
rm Dockerfile

echo "=== Getting Cloud SQL Connection Name ==="
CONNECTION_NAME=$(gcloud sql instances describe $INSTANCE_NAME --format="value(connectionName)")

# If database was not just created, check environment variable
if [ -z "$DB_PASS" ]; then
  if [ -n "$DB_PASSWORD" ]; then
    DB_PASS="$DB_PASSWORD"
  else
    echo "ERROR: Database password is not set. Please set the DB_PASSWORD environment variable before running this script."
    echo "Example: export DB_PASSWORD=\"your_database_password\""
    exit 1
  fi
fi

# Build secrets and env vars dynamically
SECRETS="/secrets/public/publicKey.pem=tinto-jwt-public-key:latest,/secrets/private/privateKey.pem=tinto-jwt-private-key:latest,/secrets/apple/privateKey.p8=tinto-apple-private-key:latest"
ENV_VARS="DB_USERNAME=$DB_USER,DB_PASSWORD=$DB_PASS,DB_REACTIVE_URL=postgresql:///tinto?host=/cloudsql/${CONNECTION_NAME},DB_JDBC_URL=jdbc:postgresql:///tinto?socketFactory=com.google.cloud.sql.postgres.SocketFactory&cloudSqlInstance=${CONNECTION_NAME},GCP_PROJECT_ID=${PROJECT_ID},GCS_BUCKET=${BUCKET_NAME},GCS_PUBLIC_URL_PREFIX=https://storage.googleapis.com/${BUCKET_NAME},JWT_PUBLIC_KEY_LOCATION=file:/secrets/public/publicKey.pem,JWT_PRIVATE_KEY_LOCATION=file:/secrets/private/privateKey.pem,JWT_EXPIRES_IN=${JWT_EXPIRES_IN:-10m},APPLE_PRIVATE_KEY=/secrets/apple/privateKey.p8"

echo "=== Deploying to Google Cloud Run ==="
gcloud run deploy $SERVICE_NAME \
  --image=$IMAGE_URL \
  --region=$REGION \
  --service-account=$SA_EMAIL \
  --add-cloudsql-instances=$CONNECTION_NAME \
  --set-secrets="$SECRETS" \
  --set-env-vars="$ENV_VARS" \
  --memory=512Mi \
  --allow-unauthenticated

echo "=== Tinto Backend successfully deployed to GCP! ==="
