using Microsoft.EntityFrameworkCore;

namespace PHome.Api.Data;

public sealed class PHomeDbContext(DbContextOptions<PHomeDbContext> options) : DbContext(options)
{
}
