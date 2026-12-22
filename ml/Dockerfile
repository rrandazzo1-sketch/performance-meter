# Riaddestramento dei modelli (opzionale): docker compose --profile training run --rm ml-train
FROM python:3.12-slim
WORKDIR /ml
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY . .
ENV PYTHONWARNINGS=ignore
CMD ["sh", "-c", "python -m pytest -q tests && python -m pm_ml.train"]
