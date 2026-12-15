from verify_levels import test_level
from grid_viewer import print_grid_routes
from solve_levels import build_level_from_paths

# Helper to verify and print
def verify_and_print(name, tiles):
    print(f"\n=================== {name} ===================")
    ok = test_level(name, tiles)
    print_grid_routes(tiles)
    if not ok:
        print(f"FAILED {name}")
    return ok
