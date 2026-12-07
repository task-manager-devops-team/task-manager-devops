terraform {
  required_providers {
    docker = {
      source  = "kreuzwerker/docker"
      version = "~> 3.0"
    }
  }
}

provider "docker" {
  host = var.docker_host
}

resource "docker_network" "net" {
  name = "taskflow-iac-net"
}

resource "docker_volume" "pgdata" {
  name = "taskflow-iac-pgdata"
}

resource "docker_image" "db" {
  name         = "postgres:16"
  keep_locally = true
}

resource "docker_image" "mailhog" {
  name         = "mailhog/mailhog:v1.0.1"
  keep_locally = true
}

resource "docker_image" "backend" {
  name         = "ghcr.io/task-manager-devops-team/taskflow-backend:${var.image_tag}"
  keep_locally = true
}

resource "docker_image" "frontend" {
  name         = "ghcr.io/task-manager-devops-team/taskflow-frontend:${var.image_tag}"
  keep_locally = true
}

resource "docker_container" "db" {
  name         = "taskflow-iac-db"
  image        = docker_image.db.image_id
  restart      = "unless-stopped"
  wait         = true
  wait_timeout = 120
  env = [
    "POSTGRES_DB=tasks",
    "POSTGRES_USER=tasks_user",
    "POSTGRES_PASSWORD=${var.db_password}",
  ]
  networks_advanced {
    name    = docker_network.net.name
    aliases = ["db"]
  }
  volumes {
    volume_name    = docker_volume.pgdata.name
    container_path = "/var/lib/postgresql/data"
  }
  healthcheck {
    test     = ["CMD-SHELL", "pg_isready -U tasks_user -d tasks"]
    interval = "5s"
    timeout  = "5s"
    retries  = 10
  }
}

resource "docker_container" "mailhog" {
  name    = "taskflow-iac-mailhog"
  image   = docker_image.mailhog.image_id
  restart = "unless-stopped"
  networks_advanced {
    name    = docker_network.net.name
    aliases = ["mailhog"]
  }
  ports {
    internal = 8025
    external = var.mail_port
  }
}

resource "docker_container" "backend" {
  name         = "taskflow-iac-backend"
  image        = docker_image.backend.image_id
  restart      = "unless-stopped"
  wait         = true
  wait_timeout = 180
  env = [
    "DB_URL=jdbc:postgresql://db:5432/tasks",
    "DB_USER=tasks_user",
    "DB_PASSWORD=${var.db_password}",
    "JWT_SECRET=${var.jwt_secret}",
    "FRONTEND_URL=http://localhost:${var.app_port}",
    "SPRING_MAIL_HOST=mailhog",
    "SPRING_MAIL_PORT=1025",
  ]
  networks_advanced {
    name    = docker_network.net.name
    aliases = ["backend"]
  }
  depends_on = [docker_container.db, docker_container.mailhog]
}

resource "docker_container" "frontend" {
  name    = "taskflow-iac-frontend"
  image   = docker_image.frontend.image_id
  restart = "unless-stopped"
  networks_advanced {
    name    = docker_network.net.name
    aliases = ["frontend"]
  }
  ports {
    internal = 8080
    external = var.app_port
  }
  depends_on = [docker_container.backend]
}
